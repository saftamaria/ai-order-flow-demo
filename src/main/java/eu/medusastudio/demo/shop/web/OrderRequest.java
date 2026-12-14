package eu.medusastudio.demo.shop.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The JSON the browser sends: { "productId": "star-projector", "quantity": 3, "customerName": "Jo Demo" }. */
public record OrderRequest(
		@NotBlank(message = "Choose a product.")
		@Size(max = 40)
		String productId,

		@Min(value = 1, message = "The quantity must be between 1 and 10.")
		@Max(value = 10, message = "The quantity must be between 1 and 10.")
		int quantity,

		@NotBlank(message = "Write a name (a made-up one is fine).")
		@Size(max = 40, message = "The name can have at most 40 characters.")
		@Pattern(regexp = "[\\p{L} .'-]+", message = "Use only letters, spaces, dots, hyphens and apostrophes.")
		String customerName) {
}
