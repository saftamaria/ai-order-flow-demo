package eu.medusastudio.demo.shop;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Service;

import eu.medusastudio.demo.core.pipeline.StepPublisher;
import eu.medusastudio.demo.core.ratelimit.DemoKind;
import eu.medusastudio.demo.core.pipeline.StepStatus;
import eu.medusastudio.demo.core.ratelimit.TryLimiter;
import eu.medusastudio.demo.shop.model.DemoOrder;
import eu.medusastudio.demo.shop.model.OrderStatus;
import eu.medusastudio.demo.shop.model.Product;
import eu.medusastudio.demo.shop.repository.OrderRepository;
import eu.medusastudio.demo.shop.steps.OrderValidator;
import eu.medusastudio.demo.shop.web.OrderRequest;

/**
 * Steps 1-3 happen while the browser waits for the answer to POST /api/orders. Then the order is handed to the
 * OrderPipeline, which runs steps 4-11 in the background and reports each one live.
 */
@Service
public class OrderService {

	public record Placed(String orderId, int remaining) {
	}

	private final AtomicInteger nextId = new AtomicInteger(1000);

	private final OrderValidator validator;
	private final OrderRepository orders;
	private final TryLimiter limiter;
	private final OrderPipeline pipeline;
	private final StepPublisher steps;
	private final Clock clock;

	public OrderService(OrderValidator validator, OrderRepository orders, TryLimiter limiter, OrderPipeline pipeline,
			StepPublisher steps, Clock clock) {
		this.validator = validator;
		this.orders = orders;
		this.limiter = limiter;
		this.pipeline = pipeline;
		this.steps = steps;
		this.clock = clock;
	}

	public Placed place(OrderRequest request, String ipHash) {
		// Step 2 first: a wrong product must not cost the visitor a try.
		Product product = validator.validate(request);
		int remaining = limiter.consume(ipHash, DemoKind.SHOP);

		String id = "DEMO-" + nextId.incrementAndGet();
		DemoOrder order = orders.save(
				new DemoOrder(id, product.getId(), request.quantity(), request.customerName().strip(), clock.instant()));

		Map<String, Object> body = new LinkedHashMap<>();
		body.put("productId", request.productId());
		body.put("quantity", request.quantity());
		body.put("customerName", order.getCustomerName());
		steps.publish(id, OrderStep.RECEIVED, StepStatus.DONE,
				"Your browser sent the order to the server, which turned it into a Java object.",
				"POST /api/orders with a JSON body. Spring reads the JSON into the record OrderRequest (Jackson does the "
						+ "conversion). The controller answers 201 Created with the order number.",
				body, null);
		steps.publish(id, OrderStep.VALIDATED, StepStatus.DONE,
				"The order makes sense: the product exists, the quantity is between 1 and 10, and there is a name.",
				"@Valid checks the annotations on OrderRequest (@NotBlank, @Min(1), @Max(10), @Size). OrderValidator then "
						+ "looks the product up in the database. Any problem stops here with HTTP 400 and costs no try.",
				Map.of("product", product.getName(), "quantity", request.quantity(), "valid", true), null);
		steps.publish(id, OrderStep.SAVED, StepStatus.DONE,
				"The order is written into the database with the status RECEIVED.",
				"OrderRepository.save(order): Spring Data JPA, with Hibernate underneath, writes INSERT INTO orders (...) "
						+ "VALUES (...). The repository is only an interface; Spring writes the code for it.",
				Map.of("table", "orders", "id", id, "status", OrderStatus.RECEIVED.name()), null);

		pipeline.start(id);
		return new Placed(id, remaining);
	}
}
