package eu.medusastudio.demo.hotel.web;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The JSON the booking form sends, e.g.
 * { "roomType": "double", "checkIn": "2027-01-15", "nights": 3, "guests": 2, "options": ["breakfast"],
 *   "channel": "booking", "guestName": "Jo Demo", "specialRequest": "We arrive around 11 pm." }.
 * The date is a string on purpose: a wrong date then gets a clear message on its own field, not "invalid JSON".
 */
public record BookingRequest(
		@NotBlank(message = "Choose a room.")
		@Size(max = 20)
		String roomType,

		@NotBlank(message = "Pick an arrival date.")
		@Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "Pick an arrival date.")
		String checkIn,

		@Min(value = 1, message = "A stay is 1 to 7 nights in the demo.")
		@Max(value = 7, message = "A stay is 1 to 7 nights in the demo.")
		int nights,

		@Min(value = 1, message = "Between 1 and 4 guests.")
		@Max(value = 4, message = "Between 1 and 4 guests.")
		int guests,

		@Size(max = 4, message = "There are only four options.")
		List<@NotBlank @Size(max = 20) String> options,

		@NotBlank(message = "Choose where the booking comes from.")
		@Size(max = 20)
		String channel,

		@NotBlank(message = "Write a name (a made-up one is fine).")
		@Size(max = 40, message = "The name can have at most 40 characters.")
		@Pattern(regexp = "[\\p{L} .'-]+", message = "Use only letters, spaces, dots, hyphens and apostrophes.")
		String guestName,

		@NotBlank(message = "Write a special request, in any language.")
		@Size(max = 280, message = "The request can have at most 280 characters.")
		String specialRequest) {
}
