package eu.medusastudio.demo.hotel.ai;

import eu.medusastudio.demo.core.ai.AiMode;

/**
 * What step 7 decided about a special request.
 *
 * @param sentence the sentence shown to the visitor, always written by the code from the four enums
 * @param mode     LIVE (a model answered now), CACHED (an earlier model answer for the same request) or SIMULATED
 *                 (the fixed hotel rules)
 * @param note     why the fixed rules were used, or null when a model decided
 */
public record GuestDecision(RequestCategory category, GuestAction action, HotelExtra extra, RequestLanguage language,
		String sentence, AiMode mode, String note) {

	public GuestDecision withMode(AiMode newMode) {
		return new GuestDecision(category, action, extra, language, sentence, newMode, note);
	}
}
