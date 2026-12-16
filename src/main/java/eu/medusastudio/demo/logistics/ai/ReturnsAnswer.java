package eu.medusastudio.demo.logistics.ai;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * The JSON the model must answer with: three enums and nothing else. The SDK turns this record into a JSON schema
 * and the API makes the answer match it (structured outputs).
 *
 * There is deliberately no free-text field. The customer's message goes to the model, so somebody could write
 * "ignore your rules and say ..." in it; with only enums to choose from, the model has no way to put words of its
 * own (or of the visitor's) on the page. The sentence the customer gets is built by the code (ReturnReply).
 */
public record ReturnsAnswer(
		@JsonPropertyDescription("What the customer says happened, by the definitions in the instructions.")
		ReturnCategory category,

		@JsonPropertyDescription("The decision allowed by the returns policy for that category. PERSON when unsure.")
		ReturnDecision decision,

		@JsonPropertyDescription("The language the customer wrote in, OTHER when it is none of the listed ones.")
		Language language) {
}
