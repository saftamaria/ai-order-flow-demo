package eu.medusastudio.demo.core.pipeline;

import java.time.Instant;
import java.util.Map;

import eu.medusastudio.demo.core.ai.AiMode;

/**
 * What the live panel receives for every step, as JSON.
 *
 * @param explanation one sentence for anybody
 * @param technical   what happens in the code: class, method, SQL, HTTP
 * @param data        the data that went in or came out of the step
 * @param aiMode      only on the AI step: LIVE, CACHED or SIMULATED
 */
public record StepEvent(
		String orderId,
		int step,
		String name,
		String title,
		StepStatus status,
		String javaClass,
		String explanation,
		String technical,
		Map<String, Object> data,
		AiMode aiMode,
		Instant timestamp) {

	public boolean isFinal() {
		return step == 11 && status != StepStatus.RUNNING;
	}
}
