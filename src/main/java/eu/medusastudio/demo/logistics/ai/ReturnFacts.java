package eu.medusastudio.demo.logistics.ai;

import java.util.Locale;

/**
 * Everything the model is told about a return. The customer's message has to go (reading it is the job), but the
 * name, the postcode and the order number never leave the server.
 *
 * @param message the customer's own words, already capped at {@link #MAX_MESSAGE} characters
 */
public record ReturnFacts(String productName, int daysSinceDelivery, int policyDays, String message) {

	public static final int MAX_MESSAGE = 280;

	public ReturnFacts {
		message = message == null ? "" : message.strip();
		if (message.length() > MAX_MESSAGE) {
			message = message.substring(0, MAX_MESSAGE);
		}
	}

	/** The same words (ignoring case and spacing) get the same decision: reuse it instead of asking again. */
	public String cacheKey() {
		return message.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ") + "|" + daysSinceDelivery;
	}
}
