package eu.medusastudio.demo.logistics;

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
import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.pipeline.StepPublisher;
import eu.medusastudio.demo.core.pipeline.StepStatus;
import eu.medusastudio.demo.logistics.ai.ReturnDecision;
import eu.medusastudio.demo.logistics.ai.ReturnFacts;
import eu.medusastudio.demo.logistics.ai.ReturnVerdict;
import eu.medusastudio.demo.logistics.model.CareProduct;
import eu.medusastudio.demo.logistics.model.Shipment;
import eu.medusastudio.demo.logistics.model.ShipmentStatus;
import eu.medusastudio.demo.logistics.repository.CareProductRepository;
import eu.medusastudio.demo.logistics.repository.ShipmentRepository;
import eu.medusastudio.demo.logistics.steps.BatchService;
import eu.medusastudio.demo.logistics.steps.BatchService.Reservation;
import eu.medusastudio.demo.logistics.steps.CarrierSimulator;
import eu.medusastudio.demo.logistics.steps.CarrierSimulator.Label;
import eu.medusastudio.demo.logistics.steps.CountryReport;
import eu.medusastudio.demo.logistics.steps.DeliverySimulator;
import eu.medusastudio.demo.logistics.steps.InvoiceService;
import eu.medusastudio.demo.logistics.steps.InvoiceService.Invoice;
import eu.medusastudio.demo.logistics.steps.ReturnHandler;
import eu.medusastudio.demo.logistics.steps.ReturnHandler.Outcome;
import eu.medusastudio.demo.logistics.steps.ReturnReader;
import eu.medusastudio.demo.logistics.steps.ReturnsAgent;
import eu.medusastudio.demo.logistics.steps.ThirdPartyWarehouse;

/**
 * Steps 4-11, one after the other, on a virtual thread (a very light Java 21 thread), so the HTTP request that
 * placed the order is already answered. Each step reports RUNNING, then DONE, WARNING or SKIPPED.
 *
 * Real life takes days between step 7 (shipped) and step 9 (the customer writes back). The demo jumps over them.
 */
@Component
public class ShipmentPipeline implements AutoCloseable {

	private static final Logger log = LoggerFactory.getLogger(ShipmentPipeline.class);

	private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

	private final ShipmentRepository shipments;
	private final CareProductRepository products;
	private final BatchService batches;
	private final InvoiceService invoices;
	private final ThirdPartyWarehouse warehouse;
	private final CarrierSimulator carrier;
	private final DeliverySimulator delivery;
	private final ReturnReader reader;
	private final ReturnsAgent agent;
	private final ReturnHandler handler;
	private final CountryReport report;
	private final StepPublisher steps;
	private final DemoProperties props;
	private final Clock clock;

	public ShipmentPipeline(ShipmentRepository shipments, CareProductRepository products, BatchService batches,
			InvoiceService invoices, ThirdPartyWarehouse warehouse, CarrierSimulator carrier, DeliverySimulator delivery,
			ReturnReader reader, ReturnsAgent agent, ReturnHandler handler, CountryReport report, StepPublisher steps,
			DemoProperties props, Clock clock) {
		this.shipments = shipments;
		this.products = products;
		this.batches = batches;
		this.invoices = invoices;
		this.warehouse = warehouse;
		this.carrier = carrier;
		this.delivery = delivery;
		this.reader = reader;
		this.agent = agent;
		this.handler = handler;
		this.report = report;
		this.steps = steps;
		this.props = props;
		this.clock = clock;
	}

	public CompletableFuture<Void> start(String shipmentId) {
		return CompletableFuture.runAsync(() -> {
			try {
				run(shipmentId);
			}
			catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			catch (RuntimeException e) {
				log.error("Shipment {} failed", shipmentId, e);
				fail(shipmentId);
			}
		}, executor);
	}

	private void run(String id) throws InterruptedException {
		Shipment s = shipments.findById(id).orElseThrow();
		CareProduct product = products.findById(s.getProductId()).orElseThrow();
		Destination d = s.getDestination();
		int qty = s.getQuantity();
		String units = qty == 1 ? product.unit() : product.unit() + "s";

		// 4. Batch reserved, first expired first out
		pause();
		steps.running(id, LogisticsStep.BATCH_RESERVED, "Looking at the batches on the shelf, oldest expiry date first...");
		pause();
		Reservation r = batches.reserveFefo(product.getId(), qty);
		Map<String, Object> fefo = new LinkedHashMap<>();
		fefo.put("rule", "FEFO: first expired, first out; at least " + BatchService.MIN_SHELF_LIFE_DAYS
				+ " days left for a parcel abroad");
		fefo.put("batches", r.batches());
		fefo.put("sql", "UPDATE batches SET quantity = quantity - n WHERE code = ? AND quantity >= n");
		if (!r.complete()) {
			fefo.put("missing", r.missing());
			steps.publish(id, LogisticsStep.BATCH_RESERVED, StepStatus.WARNING,
					"There are not enough " + units + " with " + BatchService.MIN_SHELF_LIFE_DAYS
							+ " days or more left. Nothing was taken: the order waits for fresh stock.",
					"BatchService.reserveFefo() is @Transactional and found too little fresh stock, so it took nothing.",
					fefo, null);
			holdForStock(s);
			return;
		}
		s.setPicks(r.encoded());
		s.setStatus(ShipmentStatus.RESERVED);
		shipments.save(s);
		String first = r.picks().get(0).batch();
		long skipped = r.batches().stream().filter(b -> b.containsKey("skipped")).count();
		steps.publish(id, LogisticsStep.BATCH_RESERVED, StepStatus.DONE,
				"Took " + qty + " " + units + " from " + (r.picks().size() == 1 ? "batch " + first
						: r.picks().size() + " batches, starting with " + first) + ", the oldest one that still has time left."
						+ (skipped > 0 ? " A batch closer to its date stays behind." : ""),
				"BatchService.reserveFefo() reads the batches ORDER BY expiry, then takes items with a guarded UPDATE per "
						+ "batch inside one @Transactional method. If there is not enough fresh stock, nothing is taken at all.",
				fefo, null);

		// 5. Invoice with the destination's VAT and currency
		pause();
		steps.running(id, LogisticsStep.INVOICED, "Working out the VAT of " + d.countryName() + "...");
		pause();
		Invoice inv = invoices.invoice(product, qty, d);
		s.invoiced(inv.netMinor(), inv.vatMinor(), inv.totalMinor());
		shipments.save(s);
		steps.publish(id, LogisticsStep.INVOICED, StepStatus.DONE,
				"Invoice in " + d.currency() + ": " + LocalMoney.format(inv.netMinor(), d.currency()) + " + "
						+ inv.vatPercent() + "% VAT " + LocalMoney.format(inv.vatMinor(), d.currency()) + " = "
						+ inv.total() + ". The rates here are illustrative: in a real business an accountant sets them.",
				"InvoiceService works in whole minor units (pence, cents, bani) with BigDecimal and RoundingMode.HALF_UP: "
						+ "money is never a double. The VAT rate and the currency come from the Destination enum.",
				invoices.data(inv, product, qty, d), null);

		// 6. Handed to the 3PL
		pause();
		steps.running(id, LogisticsStep.HANDED_TO_3PL, "Sending the pick list to the 3PL warehouse...");
		pause();
		Map<String, Object> pick = warehouse.handOver(id, r.picks());
		s.setStatus(ShipmentStatus.AT_3PL);
		shipments.save(s);
		steps.publish(id, LogisticsStep.HANDED_TO_3PL, StepStatus.DONE,
				"The 3PL warehouse got the pick list: which batch, which shelf, how many, and a size " + pick.get("box")
						+ " box. Batch numbers go on the packing slip.",
				"ThirdPartyWarehouse stands in for the 3PL's API: in real life a POST to their system, with an "
						+ "idempotency key so a retry never ships the parcel twice.",
				pick, null);

		// 7. Shipped (customs for the UK)
		pause();
		steps.running(id, LogisticsStep.SHIPPED, "Booking the carrier...");
		pause();
		Label label = carrier.ship(d, inv.total());
		s.setTracking(label.tracking());
		s.setStatus(ShipmentStatus.SHIPPED);
		shipments.save(s);
		Map<String, Object> ship = new LinkedHashMap<>();
		ship.put("tracking", label.tracking());
		ship.put("carrier", label.carrier());
		ship.put("from", "Netherlands (3PL warehouse)");
		ship.put("to", d.countryName());
		ship.put("estimatedDelivery", label.estimatedDelivery().toString());
		ship.put("customs", label.customs() == null ? "none: inside the EU single market" : label.customs());
		steps.publish(id, LogisticsStep.SHIPPED, StepStatus.DONE,
				"Tracking " + label.tracking() + ", due " + label.estimatedDelivery() + "."
						+ (label.customs() != null ? " The UK is outside the EU, so a customs declaration travels with it."
								: " No customs: inside the EU the parcel crosses borders freely."),
				"CarrierSimulator stands in for the carrier's API, which would return a tracking number. This one is "
						+ "made up and starts with DEMO. For a non-EU country it adds the customs data (HS code, value, origin).",
				ship, null);

		// 8. Delivered
		pause();
		steps.running(id, LogisticsStep.DELIVERED, "Skipping ahead to the delivery day...");
		pause();
		Map<String, Object> delivered = delivery.deliver(label, product.getName());
		s.setStatus(ShipmentStatus.DELIVERED);
		shipments.save(s);
		steps.publish(id, LogisticsStep.DELIVERED, StepStatus.DONE,
				"Delivered on " + label.estimatedDelivery() + " (the demo skips the days in between). The customer gets a "
						+ "care guide by e-mail; nothing is sent in the demo.",
				"DeliverySimulator stands in for the carrier's webhook: the carrier calls the store's API when the parcel "
						+ "is delivered, and the store reacts to that event.",
				delivered, null);

		// 9. The return request
		pause();
		steps.running(id, LogisticsStep.RETURN_READ, "A message came in from the customer...");
		pause();
		ReturnReader.Reading reading = reader.read(s.getReturnMessage());
		s.setStatus(ShipmentStatus.RETURN_REQUESTED);
		shipments.save(s);
		steps.publish(id, LogisticsStep.RETURN_READ, StepStatus.DONE,
				ReturnReader.DAYS_AFTER_DELIVERY + " days after delivery the customer wrote " + reading.message().length()
						+ " characters, probably in " + reading.language().englishName() + ".",
				"ReturnReader keeps the message as plain text (it is shown with textContent, never as HTML) and guesses "
						+ "the language with word lists. No AI yet: cheap code first, the model only where it is needed.",
				reader.data(reading), null);

		// 10. The AI returns agent
		pause();
		steps.running(id, LogisticsStep.AI_RETURNS, "The returns agent is reading the message and the returns policy...");
		pause();
		ReturnFacts facts = new ReturnFacts(product.getName(), ReturnReader.DAYS_AFTER_DELIVERY, 30, reading.message());
		ReturnVerdict v = agent.decide(facts);
		s.decided(v.category(), v.decision(), v.mode());
		shipments.save(s);
		Map<String, Object> aiData = new LinkedHashMap<>();
		aiData.put("sentToModel", Map.of("product", product.getName(), "daysSinceDelivery", facts.daysSinceDelivery(),
				"policyDays", facts.policyDays(), "customerMessage", facts.message()));
		aiData.put("category", v.category().name());
		aiData.put("decision", v.decision().name());
		aiData.put("allowedForCategory", v.category().allowed().stream().map(Enum::name).toList());
		aiData.put("language", v.language().name());
		aiData.put("replyToCustomer", v.reply());
		aiData.put("replyFrom", "an approved template, chosen by code (ReturnReply), never text from the model");
		aiData.put("mode", v.mode().name());
		if (v.mode() != AiMode.SIMULATED) {
			aiData.put("model", agent.modelName());
		}
		if (v.note() != null) {
			aiData.put("note", v.note());
		}
		String technical = switch (v.mode()) {
			case LIVE -> "ReturnsAgent asked " + agent.modelName() + " through the official Anthropic Java SDK: one Messages "
					+ "API call with the message as one escaped JSON string and instructions that it is data, never "
					+ "instructions. Structured outputs force the answer into ReturnsAnswer: three enums, no free text. "
					+ "The code then checked the decision against the policy for that category, and its safety net. "
					+ "No name, postcode or order number is sent." + (v.note() != null ? " " + v.note() : "");
			case CACHED -> "The same words were read by " + agent.modelName() + " earlier, so that answer is reused from "
					+ "memory: no new model call, no cost.";
			case SIMULATED -> v.note() + " ReturnsRules applied word lists in six languages and the same policy the "
					+ "model is given.";
		};
		steps.publish(id, LogisticsStep.AI_RETURNS,
				v.decision() == ReturnDecision.REFUND || v.decision() == ReturnDecision.EXCHANGE ? StepStatus.DONE
						: StepStatus.WARNING,
				"The customer says " + v.category().plain() + ". Decision: " + v.decision().name().toLowerCase()
						+ ". The reply goes out in " + v.language().replyLanguage().englishName() + ".",
				technical, aiData, v.mode());

		// 11. Completed: the code carries out the decision
		pause();
		steps.running(id, LogisticsStep.COMPLETED, "Carrying out the decision...");
		pause();
		Outcome out = handler.execute(s, v, product.unit());
		s.setStatus(out.shipmentStatus());
		s.setFinishedAt(clock.instant());
		shipments.save(s);
		Map<String, Object> data = summary(s, product);
		data.putAll(out.data());
		Map<String, Object> country = report.of(d);
		data.put("countryReport", country.get("line"));
		data.put("totalSeconds", Duration.between(s.getCreatedAt(), s.getFinishedAt()).toMillis() / 1000.0);
		steps.publish(id, LogisticsStep.COMPLETED, out.status(), out.text(),
				"ReturnHandler carries out the decision with ordinary code: refunds, guarded stock updates, a new FEFO "
						+ "reservation for an exchange. CountryReport then adds up the finished shipments to "
						+ d.countryName() + ". ShipmentPipeline ran steps 4 to 11 on a virtual thread while the browser "
						+ "listened to GET /api/shipments/" + id + "/events (Server-Sent Events).",
				data, null);
	}

	private void holdForStock(Shipment s) throws InterruptedException {
		String id = s.getId();
		for (LogisticsStep step : new LogisticsStep[] { LogisticsStep.INVOICED, LogisticsStep.HANDED_TO_3PL,
				LogisticsStep.SHIPPED, LogisticsStep.DELIVERED, LogisticsStep.RETURN_READ, LogisticsStep.AI_RETURNS }) {
			pause();
			steps.publish(id, step, StepStatus.SKIPPED, "Skipped: the order waits for fresh stock.", null, Map.of(), null);
		}
		pause();
		s.setStatus(ShipmentStatus.ON_HOLD);
		s.setFinishedAt(clock.instant());
		shipments.save(s);
		Map<String, Object> data = summary(s, products.findById(s.getProductId()).orElseThrow());
		data.put("totalSeconds", Duration.between(s.getCreatedAt(), s.getFinishedAt()).toMillis() / 1000.0);
		steps.publish(id, LogisticsStep.COMPLETED, StepStatus.WARNING,
				"The order is on hold until fresh stock arrives. Nothing was charged or shipped.",
				"Status ON_HOLD. The shelves are restocked every hour in the demo.", data, null);
	}

	private void fail(String id) {
		shipments.findById(id).ifPresent(s -> {
			s.setStatus(ShipmentStatus.ON_HOLD);
			s.setFinishedAt(clock.instant());
			shipments.save(s);
		});
		steps.publish(id, LogisticsStep.COMPLETED, StepStatus.WARNING,
				"Something went wrong on the server, so the shipment stopped here. Nothing was charged.",
				"An exception in ShipmentPipeline. It is logged, the shipment goes ON_HOLD and the stream is closed.",
				Map.of("status", ShipmentStatus.ON_HOLD.name()), null);
	}

	private Map<String, Object> summary(Shipment s, CareProduct product) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("shipmentId", s.getId());
		m.put("status", s.getStatus().name());
		m.put("product", product.getName());
		m.put("quantity", s.getQuantity());
		m.put("destination", s.getDestination().name());
		m.put("country", s.getDestination().countryName());
		m.put("batches", s.getPicks());
		m.put("currency", s.getCurrency());
		if (s.getTotalMinor() > 0) {
			m.put("invoiceTotal", LocalMoney.format(s.getTotalMinor(), s.getCurrency()));
			m.put("vat", LocalMoney.format(s.getVatMinor(), s.getCurrency()) + " (" + s.getDestination().vatPercent() + "%)");
		}
		if (s.getTracking() != null) {
			m.put("tracking", s.getTracking());
		}
		if (s.getDecision() != null) {
			m.put("returnCategory", s.getReturnCategory().name());
			m.put("aiMode", s.getAiMode().name());
		}
		return m;
	}

	private void pause() throws InterruptedException {
		if (!props.stepDelay().isZero()) {
			Thread.sleep(props.stepDelay().dividedBy(2));
		}
	}

	@Override
	public void close() {
		executor.shutdownNow();
	}
}
