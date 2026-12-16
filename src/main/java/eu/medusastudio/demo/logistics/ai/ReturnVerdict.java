package eu.medusastudio.demo.logistics.ai;

import eu.medusastudio.demo.core.ai.AiMode;

/**
 * What step 10 decided, and how.
 *
 * @param mode LIVE (a model answered now), CACHED (an earlier model answer for the same words) or SIMULATED
 *             (fixed rules)
 * @param note why the fixed rules were used, or what the code's safety net changed; null when nothing to say
 */
public record ReturnVerdict(ReturnCategory category, ReturnDecision decision, Language language, AiMode mode,
		String note) {

	public ReturnVerdict withMode(AiMode newMode) {
		return new ReturnVerdict(category, decision, language, newMode, note);
	}

	/** The sentence the customer gets, in their language when there is a template for it. */
	public String reply() {
		return ReturnReply.of(decision, language);
	}
}
