package eu.medusastudio.demo.shop;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.ai.AiDecision;
import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.ai.DecisionType;
import eu.medusastudio.demo.core.pipeline.StepPublisher;
import eu.medusastudio.demo.core.pipeline.StepStatus;
import eu.medusastudio.demo.shop.ai.OrderFacts;
import eu.medusastudio.demo.shop.ai.ShopRules;
import eu.medusastudio.demo.shop.model.DemoOrder;
import eu.medusastudio.demo.shop.model.OrderStatus;
import eu.medusastudio.demo.shop.model.Product;
import eu.medusastudio.demo.shop.repository.OrderRepository;
import eu.medusastudio.demo.shop.repository.ProductRepository;
import eu.medusastudio.demo.shop.steps.AiDecisionAgent;
import eu.medusastudio.demo.shop.steps.FulfilmentService;
import eu.medusastudio.demo.shop.steps.NotificationSimulator;
import eu.medusastudio.demo.shop.steps.PaymentSimulator;
import eu.medusastudio.demo.shop.steps.ShippingSimulator;
import eu.medusastudio.demo.shop.steps.StockService;
import eu.medusastudio.demo.shop.steps.StockService.Reservation;
import eu.medusastudio.demo.shop.steps.StockService.StockCheck;

/**
 * Steps 4-11, one after the other, on a virtual thread (a very light Java 21 thread), so the HTTP request that
 * placed the order is already answered. Each step reports RUNNING, then DONE, WARNING or SKIPPED.
 */
@Component
public class OrderPipeline implements AutoCloseable {

	private static final Logger log = LoggerFactory.getLogger(OrderPipeline.class);

	private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

	private final OrderRepository orders;
	private final ProductRepository products;
	private final StockService stock;
	private final AiDecisionAgent agent;
	private final PaymentSimulator payment;
	private final FulfilmentService fulfilment;
	private final ShippingSimulator shipping;
	private final NotificationSimulator notification;
	private final StepPublisher steps;
	private final DemoProperties props;
	private final Clock clock;

	public OrderPipeline(OrderRepository orders, ProductRepository products, StockService stock, AiDecisionAgent agent,
			PaymentSimulator payment, FulfilmentService fulfilment, ShippingSimulator shipping,
			NotificationSimulator notification, StepPublisher steps, DemoProperties props, Clock clock) {
		this.orders = orders;
		this.products = products;
		this.stock = stock;
		this.agent = agent;
		this.payment = payment;
		this.fulfilment = fulfilment;
		this.shipping = shipping;
		this.notification = notification;
		this.steps = steps;
		this.props = props;
		this.clock = clock;
	}

	public CompletableFuture<Void> start(String orderId) {
		return CompletableFuture.runAsync(() -> {
			try {
				run(orderId);
			}
			catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			catch (RuntimeException e) {
				log.error("Order {} failed", orderId, e);
				fail(orderId);
			}
		}, executor);
	}

	private void run(String id) throws InterruptedException {
		DemoOrder order = orders.findById(id).orElseThrow();
		Product product = products.findById(order.getProductId()).orElseThrow();
		int qty = order.getQuantity();

		// 4. Stock check
		pause();
		steps.running(id, OrderStep.STOCK_CHECK, "Counting the " + plural(product) + " on the shelf...");
		pause();
		StockCheck check = stock.check(product.getId(), qty);
		order.setStatus(OrderStatus.STOCK_CHECKED);
		orders.save(order);
		steps.publish(id, OrderStep.STOCK_CHECK, check.enough() ? StepStatus.DONE : StepStatus.WARNING,
				check.enough()
						? "There are " + check.inStock() + " on the shelf and you asked for " + qty + ": enough."
						: "There are only " + check.inStock() + " on the shelf and you asked for " + qty + ".",
				"StockService.check() runs SELECT quantity FROM stock WHERE id = ? inside a read-only transaction. "
						+ "Nothing is taken yet: first the agent decides what to do.",
				Map.of("table", "stock", "inStock", check.inStock(), "requested", qty, "enough", check.enough(),
						"lowStockThreshold", check.lowStockThreshold()),
				null);

		// 5. AI decision
		pause();
		steps.running(id, OrderStep.AI_DECISION, "The agent is reading the order, the stock and the shop rules...");
		pause();
		String other = products.findAll().stream().map(Product::getId).filter(pid -> !pid.equals(product.getId()))
				.findFirst().orElse("");
		OrderFacts facts = new OrderFacts(product.getId(), product.getName(), qty, check.inStock(),
				check.lowStockThreshold(), other);
		AiDecision decision = agent.decide(facts);
		order.decide(decision.decision(), decision.mode());
		order.setStatus(OrderStatus.DECIDED);
		orders.save(order);
		Map<String, Object> aiData = new LinkedHashMap<>();
		aiData.put("sentToModel", Map.of("product", product.getId(), "quantity", qty, "inStock", check.inStock(),
				"allowedDecisions", ShopRules.allowed(facts).stream().map(Enum::name).toList()));
		aiData.put("decision", decision.decision().name());
		aiData.put("reason", decision.reason());
		if (decision.suggestion() != null) {
			aiData.put("suggestion", decision.suggestion());
		}
		aiData.put("mode", decision.mode().name());
		if (decision.mode() != AiMode.SIMULATED) {
			aiData.put("model", agent.modelName());
		}
		if (decision.note() != null) {
			aiData.put("note", decision.note());
		}
		String technical = switch (decision.mode()) {
			case LIVE -> "AiDecisionAgent asked " + agent.modelName() + " through the official Anthropic Java SDK: one "
					+ "Messages API call with the order facts as JSON (product, quantity, stock, the decisions the code allows) "
					+ "and structured outputs, so the answer must match the ModelAnswer record. The code then checked the "
					+ "answer against the shop rules before using it. No name or other personal data is sent.";
			case CACHED -> "The same situation (product, quantity, stock) was decided by " + agent.modelName()
					+ " earlier, so its answer is reused from memory: no new model call, no cost.";
			case SIMULATED -> decision.note() + " ShopRules.decide() applied the same rules the model is given.";
		};
		steps.publish(id, OrderStep.AI_DECISION,
				decision.decision() == DecisionType.APPROVE || decision.decision() == DecisionType.SUGGEST_BUNDLE
						? StepStatus.DONE : StepStatus.WARNING,
				decision.reason(), technical, aiData, decision.mode());

		if (decision.decision() == DecisionType.MANUAL_REVIEW) {
			holdForReview(order);
			return;
		}

		// 6. Payment
		pause();
		steps.running(id, OrderStep.PAYMENT, "Asking the (pretend) bank to authorise the payment...");
		pause();
		Map<String, Object> paid = payment.authorise(order, product);
		order.setStatus(OrderStatus.PAID);
		orders.save(order);
		steps.publish(id, OrderStep.PAYMENT, StepStatus.DONE,
				"Order total " + paid.get("orderTotal") + ". Charged: " + paid.get("charged") + ". It is on the house: the founder pays.",
				"PaymentSimulator stands in for a payment provider's API. There is no card form and no real payment, "
						+ "ever. A real shop would get back an authorisation id like the one in the data.",
				paid, null);

		// 7. Stock reserved
		pause();
		steps.running(id, OrderStep.STOCK_RESERVED, "Taking the items off the shelf...");
		pause();
		Reservation r = stock.reserve(product.getId(), qty);
		order.setReserved(r.reserved());
		order.setStatus(OrderStatus.RESERVED);
		orders.save(order);
		Map<String, Object> resData = new LinkedHashMap<>();
		resData.put("sql", "UPDATE stock SET quantity = quantity - " + r.reserved() + " WHERE id = '" + product.getId()
				+ "' AND quantity >= " + r.reserved());
		resData.put("before", r.before());
		resData.put("after", r.after());
		resData.put("reserved", r.reserved());
		resData.put("backordered", r.backordered());
		resData.put("restockAlert", r.restockAlert());
		String resText = r.reserved() == 0
				? "Nothing could be taken: the shelf is empty. The order waits for the next restock."
				: "Took " + r.reserved() + " off the shelf: stock went from " + r.before() + " to " + r.after() + "."
						+ (r.backordered() > 0 ? " " + r.backordered() + " will follow after the restock." : "")
						+ (r.restockAlert() ? " Stock is now below " + product.getLowStockThreshold() + ": restock alert sent." : "");
		steps.publish(id, OrderStep.STOCK_RESERVED,
				r.reserved() == 0 || r.backordered() > 0 || r.restockAlert() ? StepStatus.WARNING : StepStatus.DONE,
				resText,
				"StockService.reserve() is @Transactional: the read and the UPDATE are one unit of work. The WHERE "
						+ "quantity >= n guard means two orders at the same moment can never both take the last item.",
				resData, null);

		boolean nothingToShip = r.reserved() == 0;
		String awb = null;

		// 8. Warehouse
		pause();
		if (nothingToShip) {
			skip(id, OrderStep.WAREHOUSE, "Nothing to pack yet: the items are not in stock.");
		}
		else {
			steps.running(id, OrderStep.WAREHOUSE, "Packing the box...");
			pause();
			Map<String, Object> pick = fulfilment.pickList(product, r.reserved());
			order.setStatus(OrderStatus.PICKED);
			orders.save(order);
			steps.publish(id, OrderStep.WAREHOUSE, StepStatus.DONE,
					"Picked " + r.reserved() + " from shelf " + product.getShelf() + " and packed them in a size " + pick.get("box") + " box.",
					"FulfilmentService builds the picking list: which shelf, which product, how many, and the box size. "
							+ "In a real warehouse this list goes to a scanner or a warehouse system.",
					pick, null);
		}

		// 9. Shipping
		pause();
		if (nothingToShip) {
			skip(id, OrderStep.SHIPPING, "No label yet: nothing ships until the restock.");
		}
		else {
			steps.running(id, OrderStep.SHIPPING, "Printing the shipping label...");
			pause();
			ShippingSimulator.Label label = shipping.createLabel();
			awb = label.awb();
			order.setAwb(awb);
			order.setStatus(OrderStatus.SHIPPED);
			orders.save(order);
			steps.publish(id, OrderStep.SHIPPING, StepStatus.DONE,
					"Label " + awb + " is on the box. Estimated delivery: " + label.estimatedDelivery() + ".",
					"ShippingSimulator stands in for a courier's API, which would return a tracking number (AWB). This "
							+ "one is made up and starts with DEMO. The date skips weekends.",
					Map.of("awb", awb, "carrier", label.carrier(), "estimatedDelivery", label.estimatedDelivery().toString()),
					null);
		}

		// 10. Notification
		pause();
		steps.running(id, OrderStep.NOTIFICATION, "Writing the e-mail to the customer...");
		pause();
		Map<String, Object> mail = notification.compose(order, product, decision.decision(), awb);
		order.setStatus(OrderStatus.NOTIFIED);
		orders.save(order);
		steps.publish(id, OrderStep.NOTIFICATION, StepStatus.DONE,
				"This is the e-mail the customer would get. Nothing is sent in the demo.",
				"NotificationSimulator composes the message. A real shop would put it on a queue and let an e-mail or "
						+ "SMS service send it, so a slow mail server never slows down the order.",
				mail, null);

		finish(order, nothingToShip || r.backordered() > 0 ? StepStatus.WARNING : StepStatus.DONE,
				nothingToShip ? "Order accepted. It ships after the restock."
						: r.backordered() > 0 ? "Order completed: part shipped now, the rest after the restock."
								: "Order completed.");
	}

	private void holdForReview(DemoOrder order) throws InterruptedException {
		String id = order.getId();
		String why = "Skipped: a person checks the order first.";
		for (OrderStep s : new OrderStep[] { OrderStep.PAYMENT, OrderStep.STOCK_RESERVED, OrderStep.WAREHOUSE,
				OrderStep.SHIPPING, OrderStep.NOTIFICATION }) {
			pause();
			skip(id, s, why);
		}
		pause();
		order.setStatus(OrderStatus.ON_HOLD);
		order.setFinishedAt(clock.instant());
		orders.save(order);
		steps.publish(id, OrderStep.COMPLETED, StepStatus.WARNING,
				"The order is on hold for a person to check. Nothing was charged and no stock was taken.",
				"Status ON_HOLD. The agent may stop the automatic flow: a big order goes to a person instead of being "
						+ "paid, packed and shipped by the code. This is the safety valve of an AI step.",
				summary(order), null);
	}

	private void finish(DemoOrder order, StepStatus status, String text) throws InterruptedException {
		pause();
		order.setStatus(OrderStatus.COMPLETED);
		order.setFinishedAt(clock.instant());
		orders.save(order);
		steps.publish(order.getId(), OrderStep.COMPLETED, status, text,
				"Status COMPLETED. OrderPipeline ran steps 4 to 11 on a virtual thread while the browser listened to "
						+ "GET /api/orders/" + order.getId() + "/events (Server-Sent Events).",
				summary(order), null);
	}

	private void fail(String id) {
		orders.findById(id).ifPresent(o -> {
			o.setStatus(OrderStatus.ON_HOLD);
			o.setFinishedAt(clock.instant());
			orders.save(o);
		});
		steps.publish(id, OrderStep.COMPLETED, StepStatus.WARNING,
				"Something went wrong on the server, so the order stopped here. Nothing was charged.",
				"An exception in OrderPipeline. It is logged, the order goes ON_HOLD and the stream is closed.",
				Map.of("status", OrderStatus.ON_HOLD.name()), null);
	}

	private Map<String, Object> summary(DemoOrder order) {
		Map<String, Object> s = new LinkedHashMap<>();
		s.put("orderId", order.getId());
		s.put("status", order.getStatus().name());
		s.put("decision", order.getDecision() == null ? null : order.getDecision().name());
		s.put("aiMode", order.getAiMode() == null ? null : order.getAiMode().name());
		s.put("quantity", order.getQuantity());
		s.put("reserved", order.getReserved());
		if (order.getAwb() != null) {
			s.put("awb", order.getAwb());
		}
		s.put("totalSeconds", Duration.between(order.getCreatedAt(), order.getFinishedAt()).toMillis() / 1000.0);
		return s;
	}

	private void skip(String id, OrderStep step, String why) {
		steps.publish(id, step, StepStatus.SKIPPED, why, null, Map.of(), null);
	}

	private void pause() throws InterruptedException {
		if (!props.stepDelay().isZero()) {
			Thread.sleep(props.stepDelay().dividedBy(2));
		}
	}

	private static String plural(Product p) {
		return p.getName().toLowerCase().replace("galaxy star projector", "projectors").replace("extra slide pack", "slide packs");
	}

	@Override
	public void close() {
		executor.shutdownNow();
	}
}
