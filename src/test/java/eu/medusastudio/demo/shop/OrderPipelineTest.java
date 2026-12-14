package eu.medusastudio.demo.shop;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.pipeline.EventHub;
import eu.medusastudio.demo.core.pipeline.StepEvent;
import eu.medusastudio.demo.core.pipeline.StepStatus;
import eu.medusastudio.demo.shop.model.OrderStatus;
import eu.medusastudio.demo.shop.repository.OrderRepository;
import eu.medusastudio.demo.shop.repository.ProductRepository;
import eu.medusastudio.demo.shop.web.OrderRequest;

@SpringBootTest
class OrderPipelineTest {

	@Autowired
	OrderService service;

	@Autowired
	EventHub hub;

	@Autowired
	OrderRepository orders;

	@Autowired
	ProductRepository products;

	@Autowired
	DemoData demoData;

	private int ip = 0;

	@BeforeEach
	void fullShelves() {
		demoData.restock();
	}

	private List<StepEvent> runToEnd(String productId, int qty) throws InterruptedException {
		String id = service.place(new OrderRequest(productId, qty, "Jo Demo"), "pipeline-test-" + (ip++) + "-" + qty).orderId();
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

	@Test
	void threeProjectorsSuggestTheSlidePackAndTakeThreeFromTheShelf() throws Exception {
		List<StepEvent> events = runToEnd("star-projector", 3);

		assertThat(events.stream().filter(e -> e.status() != StepStatus.RUNNING).map(StepEvent::step))
				.containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11);
		StepEvent ai = last(events, 5);
		assertThat(ai.data()).containsEntry("decision", "SUGGEST_BUNDLE").containsEntry("suggestion", "slide-pack");
		assertThat(ai.aiMode()).isEqualTo(AiMode.SIMULATED);
		assertThat(last(events, 7).data()).containsEntry("before", 7).containsEntry("after", 4);
		assertThat(last(events, 9).data().get("awb").toString()).startsWith("DEMO-AWB-");
		assertThat(last(events, 11).status()).isEqualTo(StepStatus.DONE);
		assertThat(products.findById("star-projector").orElseThrow().getQuantity()).isEqualTo(4);
		assertThat(orders.findById(events.get(0).orderId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.COMPLETED);
	}

	@Test
	void nineProjectorsGoToAPersonAndNothingIsTaken() throws Exception {
		List<StepEvent> events = runToEnd("star-projector", 9);

		assertThat(last(events, 5).data()).containsEntry("decision", "MANUAL_REVIEW");
		for (int step = 6; step <= 10; step++) {
			assertThat(last(events, step).status()).isEqualTo(StepStatus.SKIPPED);
		}
		assertThat(last(events, 11).status()).isEqualTo(StepStatus.WARNING);
		assertThat(products.findById("star-projector").orElseThrow().getQuantity()).isEqualTo(7);
		assertThat(orders.findById(events.get(0).orderId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.ON_HOLD);
	}

	@Test
	void moreProjectorsThanOnTheShelfAreSplit() throws Exception {
		runToEnd("star-projector", 5); // 7 -> 2
		List<StepEvent> events = runToEnd("star-projector", 4);

		assertThat(last(events, 5).data()).containsEntry("decision", "SPLIT_SHIPMENT");
		assertThat(last(events, 7).data()).containsEntry("reserved", 2).containsEntry("backordered", 2);
		assertThat(last(events, 11).status()).isEqualTo(StepStatus.WARNING);
	}

	@Test
	void anEmptyShelfMeansBackorder() throws Exception {
		runToEnd("star-projector", 7); // 7 -> 0
		List<StepEvent> events = runToEnd("star-projector", 1);

		assertThat(last(events, 5).data()).containsEntry("decision", "BACKORDER");
		assertThat(last(events, 8).status()).isEqualTo(StepStatus.SKIPPED);
		assertThat(last(events, 9).status()).isEqualTo(StepStatus.SKIPPED);
		assertThat(last(events, 10).status()).isEqualTo(StepStatus.DONE);
	}
}
