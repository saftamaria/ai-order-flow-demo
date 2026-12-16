package eu.medusastudio.demo.logistics.steps;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.logistics.ai.Language;
import eu.medusastudio.demo.logistics.ai.ReturnsRules;

/**
 * Step 9. A few days after delivery the customer writes to the returns desk. Before any AI, plain code reads the
 * message: how long it is and which language it is probably in (word lists, see ReturnsRules).
 */
@Component
public class ReturnReader {

	/** In the demo the customer always writes this many days after delivery. */
	public static final int DAYS_AFTER_DELIVERY = 3;

	public record Reading(String message, Language language) {
	}

	public Reading read(String message) {
		return new Reading(message, ReturnsRules.language(message));
	}

	public Map<String, Object> data(Reading r) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("message", r.message());
		m.put("characters", r.message().length());
		m.put("daysAfterDelivery", DAYS_AFTER_DELIVERY);
		m.put("language", r.language().name());
		m.put("languageName", r.language().englishName());
		m.put("detectedBy", "ReturnsRules.language(): common words and letters, no AI");
		return m;
	}
}
