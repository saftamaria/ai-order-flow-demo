package eu.medusastudio.demo.shop.ai;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import eu.medusastudio.demo.core.ai.DecisionType;

/**
 * The JSON the model must answer with. The SDK turns this record into a JSON schema and the API guarantees the
 * answer matches it (structured outputs), so there is no free-form text to parse.
 */
public record ModelAnswer(
		@JsonPropertyDescription("One of the allowedDecisions from the order facts.")
		DecisionType decision,

		@JsonPropertyDescription("For the customer: one or two short plain-English sentences, at most 220 characters, no greeting.")
		String reason,

		@JsonPropertyDescription("The id of the product to suggest when the decision is SUGGEST_BUNDLE, otherwise an empty string.")
		String suggestion) {
}
