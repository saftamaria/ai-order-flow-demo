package eu.medusastudio.demo.logistics;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.pipeline.EventHub;
import eu.medusastudio.demo.core.pipeline.StepEvent;
import eu.medusastudio.demo.core.pipeline.StepStatus;
import eu.medusastudio.demo.logistics.model.ShipmentStatus;
import eu.medusastudio.demo.logistics.repository.BatchRepository;
import eu.medusastudio.demo.logistics.repository.ShipmentRepository;
import eu.medusastudio.demo.logistics.web.ShipmentRequest;

@SpringBootTest
class ShipmentPipelineTest {

	@Autowired
	ShipmentService service;

	@Autowired
	EventHub hub;

	@Autowired
	ShipmentRepository shipments;

	@Autowired
	BatchRepository batches;

	@Autowired
	LogisticsData data;

	/** A new "visitor" for every shipment, so the try limit never gets in the way. */
	private static final AtomicInteger IP = new AtomicInteger();

	@BeforeEach
	void fullShelves() {
		data.restock();
	}

	private List<StepEvent> runToEnd(String product, int qty, String country, String postcode, String message)
			throws InterruptedException {
		String id = service.place(new ShipmentRequest(product, qty, country, postcode, "Jo Demo", message),
				"logistics-test-" + IP.incrementAndGet()).shipmentId();
		for (int i = 0; i < 250; i++) {
			List<StepEvent> events = hub.eventsOf(id);
			if (!events.isEmpty() && events.get(events.size() - 1).isFinal()) {
				return events;
			}
			Thread.sleep(20);
		}
		throw new AssertionError("The pipeline did not finish");
	}

	private static StepEvent last(List<StepEvent> events, int step) {
		return events.stream().filter(e -> e.step() == step && e.status() != StepStatus.RUNNING).reduce((a, b) -> b)
				.orElseThrow();
	}

	private int left(String batch) {
		return batches.findById(batch).orElseThrow().getQuantity();
	}

	@Test
	void aCrackedJarToGermanyIsRefundedAndWrittenOff() throws Exception {
		List<StepEvent> events = runToEnd("barrier-cream", 2, "DE", "10115",
				"The jar arrived cracked and the cream leaked into the box.");

		assertThat(events.stream().filter(e -> e.status() != StepStatus.RUNNING).map(StepEvent::step))
				.containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11);
		// FEFO: BC-L1 is too close to its date, so the two jars come from BC-L2 (4 -> 2).
		assertThat(left("BC-L1")).isEqualTo(6);
		assertThat(left("BC-L2")).isEqualTo(2);
		// 2 x €24.00 = €48.00, + 19% = €9.12
		assertThat(last(events, 5).data()).containsEntry("net", "€48.00").containsEntry("vat", "€9.12")
				.containsEntry("total", "€57.12");
		assertThat(last(events, 7).data()).containsEntry("customs", "none: inside the EU single market");
		StepEvent ai = last(events, 10);
		assertThat(ai.aiMode()).isEqualTo(AiMode.SIMULATED);
		assertThat(ai.data()).containsEntry("category", "DAMAGED").containsEntry("decision", "REFUND");
		StepEvent end = last(events, 11);
		assertThat(end.status()).isEqualTo(StepStatus.DONE);
		assertThat(end.data()).containsEntry("refund", "€57.12 (simulated)").containsEntry("writtenOff", 2);
		assertThat(end.data().get("countryReport").toString()).startsWith("Germany");
		assertThat(left("BC-L2")).isEqualTo(2);
		assertThat(shipments.findById(end.orderId()).orElseThrow().getStatus()).isEqualTo(ShipmentStatus.COMPLETED);
	}

	@Test
	void fiveJarsAreSplitAcrossTwoBatchesAndAnUnopenedReturnGoesBack() throws Exception {
		List<StepEvent> events = runToEnd("barrier-cream", 5, "PL", "00-001",
				"Ich habe es mir anders überlegt. Die Creme ist noch originalverpackt.");

		assertThat(shipments.findById(events.get(0).orderId()).orElseThrow().getPicks()).isEqualTo("BC-L2:4,BC-L3:1");
		assertThat(last(events, 5).data()).containsEntry("currency", "PLN");
		assertThat(last(events, 9).data()).containsEntry("language", "DE");
		assertThat(last(events, 10).data()).containsEntry("decision", "REFUND");
		assertThat((String) last(events, 10).data().get("replyToCustomer")).startsWith("Ihre Rücksendung");
		assertThat(last(events, 11).data()).containsEntry("restocked", 5);
		assertThat(left("BC-L2")).isEqualTo(4);
		assertThat(left("BC-L3")).isEqualTo(40);
	}

	@Test
	void theUkNeedsCustomsAndPounds() throws Exception {
		List<StepEvent> events = runToEnd("night-serum", 1, "UK", "SW1A 1AA",
				"Ho ordinato il siero ma è arrivata una crema solare: prodotto sbagliato.");

		// €32.00 x 0.85 = £27.20, + 20% = £5.44
		assertThat(last(events, 5).data()).containsEntry("total", "£32.64");
		assertThat(last(events, 7).data().get("customs")).isInstanceOf(Map.class);
		assertThat(last(events, 10).data()).containsEntry("decision", "EXCHANGE");
		assertThat(last(events, 11).data().get("replacementTracking").toString()).startsWith("DEMO-TRK-");
		// One for the order and one for the replacement, both from NS-L2 (NS-L1 is too close to its date).
		assertThat(left("NS-L2")).isEqualTo(1);
	}

	@Test
	void aSkinReactionGoesToAPerson() throws Exception {
		List<StepEvent> events = runToEnd("spf-fluid", 1, "FR", "75001",
				"J'ai une réaction sur la peau depuis que j'utilise la crème.");

		assertThat(last(events, 10).status()).isEqualTo(StepStatus.WARNING);
		assertThat(last(events, 11).status()).isEqualTo(StepStatus.WARNING);
		assertThat(shipments.findById(events.get(0).orderId()).orElseThrow().getStatus())
				.isEqualTo(ShipmentStatus.WITH_A_PERSON);
	}

	@Test
	void notEnoughFreshStockPutsTheShipmentOnHold() throws Exception {
		// NS-L2 (3) + NS-L3 (30) fresh: take them almost all, then ask for more than is left.
		runToEnd("night-serum", 5, "IT", "00184", "Non mi piace, ma il flacone è sigillato.");
		for (int i = 0; i < 6; i++) {
			runToEnd("night-serum", 5, "IT", "00184", "Non mi piace, l'ho aperto e usato.");
		}
		List<StepEvent> events = runToEnd("night-serum", 5, "IT", "00184", "The bottle is broken.");

		assertThat(last(events, 4).status()).isEqualTo(StepStatus.WARNING);
		assertThat(last(events, 10).status()).isEqualTo(StepStatus.SKIPPED);
		assertThat(last(events, 11).status()).isEqualTo(StepStatus.WARNING);
	}
}
