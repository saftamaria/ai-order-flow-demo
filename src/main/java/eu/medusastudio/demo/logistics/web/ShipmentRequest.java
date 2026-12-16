package eu.medusastudio.demo.logistics.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The JSON the store sends:
 * { "productId": "barrier-cream", "quantity": 2, "destination": "DE", "postcode": "10115",
 *   "customerName": "Jo Demo", "returnMessage": "The jar arrived cracked." }.
 *
 * returnMessage is what the customer will write after delivery. The demo asks for it up front, so a single run
 * can show the whole journey, including the return.
 */
public record ShipmentRequest(
		@NotBlank(message = "Choose a product.")
		@Size(max = 40)
		String productId,

		@Min(value = 1, message = "The quantity must be between 1 and 5.")
		@Max(value = 5, message = "The quantity must be between 1 and 5.")
		int quantity,

		@NotBlank(message = "Choose a country.")
		@Size(max = 4)
		String destination,

		@NotBlank(message = "Write a postcode (the example one is fine).")
		@Size(max = 12, message = "The postcode is too long.")
		@Pattern(regexp = "[A-Za-z0-9 -]+", message = "Use only letters, digits, spaces and hyphens.")
		String postcode,

		@NotBlank(message = "Write a name (a made-up one is fine).")
		@Size(max = 40, message = "The name can have at most 40 characters.")
		@Pattern(regexp = "[\\p{L} .'-]+", message = "Use only letters, spaces, dots, hyphens and apostrophes.")
		String customerName,

		@NotBlank(message = "Write what the customer says after delivery, or pick an example.")
		@Size(max = 280, message = "Keep the message to 280 characters.")
		String returnMessage) {
}
