package eu.medusastudio.demo.hotel.ai;

import java.util.EnumSet;
import java.util.Set;

/** What a special request is about. The agent sorts every request into exactly one of these. */
public enum RequestCategory {

	LATE_ARRIVAL("a late arrival"),
	EARLY_CHECK_IN("an early check-in"),
	LATE_CHECK_OUT("a late check-out"),
	QUIET_ROOM("a quiet room"),
	CELEBRATION("a celebration"),
	DIETARY_OR_ALLERGY("a diet or an allergy"),
	ACCESSIBILITY("accessibility needs"),
	PARKING("parking"),
	COMPLAINT("a complaint"),
	OTHER("something else");

	/** Health, safety and unhappy guests: never handled by the code alone, whatever a model says. */
	public static final Set<RequestCategory> ALWAYS_A_PERSON = EnumSet.of(DIETARY_OR_ALLERGY, ACCESSIBILITY, COMPLAINT);

	private final String words;

	RequestCategory(String words) {
		this.words = words;
	}

	/** For sentences, e.g. "a late arrival". */
	public String words() {
		return words;
	}
}
