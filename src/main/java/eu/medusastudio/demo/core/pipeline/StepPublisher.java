package eu.medusastudio.demo.core.pipeline;

import java.time.Clock;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.core.ai.AiMode;

/** Turns "step X of order (or shipment, or booking) Y happened" into a StepEvent and hands it to the EventHub. */
@Component
public class StepPublisher {

	private final EventHub hub;
	private final Clock clock;

	public StepPublisher(EventHub hub, Clock clock) {
		this.hub = hub;
		this.clock = clock;
	}

	public void running(String orderId, PipelineStep step, String explanation) {
		publish(orderId, step, StepStatus.RUNNING, explanation, null, Map.of(), null);
	}

	public void publish(String orderId, PipelineStep step, StepStatus status, String explanation, String technical,
			Map<String, Object> data, AiMode aiMode) {
		hub.publish(new StepEvent(orderId, step.number(), step.name(), step.title(), status, step.javaClass(),
				explanation, technical, data, aiMode, clock.instant()));
	}
}
