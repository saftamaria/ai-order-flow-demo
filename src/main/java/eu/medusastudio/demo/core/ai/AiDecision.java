package eu.medusastudio.demo.core.ai;

/**
 * What step 5 decided.
 *
 * @param suggestion the id of a product to suggest, or null
 * @param mode       LIVE (a model answered now), CACHED (an earlier model answer for the same situation) or
 *                   SIMULATED (fixed rules)
 * @param note       why the fixed rules were used, or null when a model decided
 */
public record AiDecision(DecisionType decision, String reason, String suggestion, AiMode mode, String note) {

	public AiDecision withMode(AiMode newMode) {
		return new AiDecision(decision, reason, suggestion, newMode, note);
	}
}
