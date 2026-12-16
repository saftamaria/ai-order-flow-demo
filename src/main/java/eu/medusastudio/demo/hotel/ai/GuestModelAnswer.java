package eu.medusastudio.demo.hotel.ai;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * The JSON the model must answer with: four enums and nothing else. There is no free-text field on purpose. The
 * guest's request is free text written by a visitor, so if the answer could carry text, a visitor could try to make
 * the page show anything. With enums only, the worst a crafted request can do is pick a wrong category, and the code
 * checks that too (GuestRequestAgent.check).
 */
public record GuestModelAnswer(
		@JsonPropertyDescription("What the request is about.")
		RequestCategory category,

		@JsonPropertyDescription("What the hotel does with it, following the hotel rules in the system prompt.")
		GuestAction action,

		@JsonPropertyDescription("The extra to offer when action is OFFER_EXTRA (one of extrasOnOffer), otherwise NONE.")
		HotelExtra extra,

		@JsonPropertyDescription("The language the request is written in.")
		RequestLanguage language) {
}
