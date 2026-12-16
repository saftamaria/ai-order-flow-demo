package eu.medusastudio.demo.logistics;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Service;

import eu.medusastudio.demo.core.pipeline.StepPublisher;
import eu.medusastudio.demo.core.pipeline.StepStatus;
import eu.medusastudio.demo.core.ratelimit.DemoKind;
import eu.medusastudio.demo.core.ratelimit.TryLimiter;
import eu.medusastudio.demo.logistics.model.Shipment;
import eu.medusastudio.demo.logistics.model.ShipmentStatus;
import eu.medusastudio.demo.logistics.repository.ShipmentRepository;
import eu.medusastudio.demo.logistics.steps.ShipmentValidator;
import eu.medusastudio.demo.logistics.steps.ShipmentValidator.Checked;
import eu.medusastudio.demo.logistics.web.ShipmentRequest;

/**
 * Steps 1-3 happen while the browser waits for the answer to POST /api/shipments. Then the shipment is handed to
 * the ShipmentPipeline, which runs steps 4-11 in the background and reports each one live.
 */
@Service
public class ShipmentService {

	public record Placed(String shipmentId, int remaining) {
	}

	private final AtomicInteger nextId = new AtomicInteger(1000);

	private final ShipmentValidator validator;
	private final ShipmentRepository shipments;
	private final TryLimiter limiter;
	private final ShipmentPipeline pipeline;
	private final StepPublisher steps;
	private final Clock clock;

	public ShipmentService(ShipmentValidator validator, ShipmentRepository shipments, TryLimiter limiter,
			ShipmentPipeline pipeline, StepPublisher steps, Clock clock) {
		this.validator = validator;
		this.shipments = shipments;
		this.limiter = limiter;
		this.pipeline = pipeline;
		this.steps = steps;
		this.clock = clock;
	}

	public Placed place(ShipmentRequest request, String ipHash) {
		// Step 2 first: a wrong postcode must not cost the visitor a try.
		Checked ok = validator.validate(request);
		int remaining = limiter.consume(ipHash, DemoKind.LOGISTICS);

		String id = "SHIP-" + nextId.incrementAndGet();
		Destination d = ok.destination();
		Shipment s = shipments.save(new Shipment(id, ok.product().getId(), request.quantity(), d, ok.postcode(),
				request.customerName().strip(), ok.message(), clock.instant()));

		Map<String, Object> body = new LinkedHashMap<>();
		body.put("store", d.store());
		body.put("productId", ok.product().getId());
		body.put("quantity", request.quantity());
		body.put("destination", d.name());
		body.put("postcode", ok.postcode());
		body.put("customerName", s.getCustomerName());
		body.put("returnMessage", "(kept for step 9: the customer writes it after delivery)");
		steps.publish(id, LogisticsStep.RECEIVED, StepStatus.DONE,
				"The " + d.store() + " sent the order to the server: " + request.quantity() + " × " + ok.product().getName()
						+ " for " + d.countryName() + ".",
				"POST /api/shipments with a JSON body. Spring reads it into the record ShipmentRequest (Jackson does the "
						+ "conversion). The controller answers 201 Created with the shipment number.",
				body, null);

		Map<String, Object> checked = new LinkedHashMap<>();
		checked.put("country", d.countryName());
		checked.put("postcode", ok.postcode());
		checked.put("postcodeRule", d.postcodeHint());
		checked.put("postcodeValid", true);
		checked.put("payment", "authorised (simulated: no card, no money)");
		steps.publish(id, LogisticsStep.CHECKED, StepStatus.DONE,
				"The postcode " + ok.postcode() + " has the right format for " + d.countryName()
						+ ", and the (pretend) payment is authorised.",
				"@Valid checks the annotations on ShipmentRequest (@NotBlank, @Min(1), @Max(5), @Size, @Pattern). "
						+ "ShipmentValidator then checks the product in the database and the postcode against the "
						+ "country's own format (a regular expression per country, in the Destination enum). Any problem "
						+ "stops here with HTTP 400 and costs no try.",
				checked, null);

		steps.publish(id, LogisticsStep.SAVED, StepStatus.DONE,
				"The shipment is written into the database with the status RECEIVED.",
				"ShipmentRepository.save(shipment): Spring Data JPA, with Hibernate underneath, writes INSERT INTO "
						+ "shipments (...) VALUES (...). The repository is only an interface; Spring writes the code for it.",
				Map.of("table", "shipments", "id", id, "status", ShipmentStatus.RECEIVED.name()), null);

		pipeline.start(id);
		return new Placed(id, remaining);
	}
}
