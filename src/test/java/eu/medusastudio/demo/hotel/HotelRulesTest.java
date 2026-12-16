package eu.medusastudio.demo.hotel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import eu.medusastudio.demo.hotel.ai.GuestAction;
import eu.medusastudio.demo.hotel.ai.GuestDecision;
import eu.medusastudio.demo.hotel.ai.GuestRequestFacts;
import eu.medusastudio.demo.hotel.ai.HotelExtra;
import eu.medusastudio.demo.hotel.ai.HotelRules;
import eu.medusastudio.demo.hotel.ai.RequestCategory;
import eu.medusastudio.demo.hotel.ai.RequestLanguage;
import eu.medusastudio.demo.hotel.catalog.HotelOption;
import eu.medusastudio.demo.hotel.catalog.RoomType;

/** The fixed hotel rules: keywords in six languages, the language guess, and what each kind of request allows. */
class HotelRulesTest {

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', textBlock = """
			We arrive around 11 pm, our flight lands late.                               | LATE_ARRIVAL       | EN
			Wir feiern unseren Hochzeitstag. Ist eine kleine Überraschung möglich?       | CELEBRATION        | DE
			Mon fils est allergique aux noix, merci de prévenir la cuisine.             | DIETARY_OR_ALLERGY | FR
			Potremmo avere una camera tranquilla, lontano dall'ascensore?                | QUIET_ROOM         | IT
			Tatăl meu folosește scaun cu rotile, avem nevoie de o cameră accesibilă.    | ACCESSIBILITY      | RO
			Llegamos temprano, ¿podemos hacer el check-in antes?                         | EARLY_CHECK_IN     | ES
			Is there parking for our car? We are driving from Bergen.                    | PARKING            | EN
			Could we have a late check-out on Sunday?                                    | LATE_CHECK_OUT     | EN
			Wir kommen erst um 23 Uhr an.                                                | LATE_ARRIVAL       | DE
			Last time the room was dirty and nobody answered. I want a refund.          | COMPLAINT          | EN
			Can you recommend a good fish restaurant?                                    | OTHER              | EN
			""")
	void sortsRequestsAndGuessesTheLanguage(String request, RequestCategory category, RequestLanguage language) {
		assertThat(HotelRules.classify(request)).isEqualTo(category);
		assertThat(HotelRules.detectLanguage(request)).isEqualTo(language);
	}

	@Test
	void aSafetyWordWinsOverEverythingElse() {
		assertThat(HotelRules.classify("A quiet room please, and a birthday cake, but my wife has a peanut allergy"))
				.isEqualTo(RequestCategory.DIETARY_OR_ALLERGY);
		// "minute" must not be read as "nut"
		assertThat(HotelRules.classify("We arrive a minute after midnight")).isEqualTo(RequestCategory.LATE_ARRIVAL);
	}

	@Test
	void anotherScriptIsOtherLanguage() {
		assertThat(HotelRules.detectLanguage("Мы приедем поздно вечером")).isEqualTo(RequestLanguage.OTHER);
		assertThat(HotelRules.detectLanguage("12345 !!!")).isEqualTo(RequestLanguage.OTHER);
	}

	@Test
	void allergiesAccessibilityAndComplaintsOnlyGoToAPerson() {
		for (RequestCategory c : RequestCategory.ALWAYS_A_PERSON) {
			assertThat(HotelRules.allowedActions(c, Set.of())).containsExactly(GuestAction.FRONT_DESK);
		}
	}

	@Test
	void aCelebrationIsOfferedACakeAndNothingAlreadyBooked() {
		GuestDecision d = HotelRules.decide(facts("Wir feiern unseren Hochzeitstag", EnumSet.noneOf(HotelOption.class)), "rules");
		assertThat(d.action()).isEqualTo(GuestAction.OFFER_EXTRA);
		assertThat(d.extra()).isEqualTo(HotelExtra.CELEBRATION_CAKE);
		assertThat(d.sentence()).contains("celebration cake");

		assertThat(HotelRules.extrasOnOffer(RequestCategory.CELEBRATION, EnumSet.of(HotelOption.LATE_CHECKOUT, HotelOption.SPA)))
				.containsExactly(HotelExtra.CELEBRATION_CAKE);
		GuestDecision booked = HotelRules.decide(facts("Late check-out please", EnumSet.of(HotelOption.LATE_CHECKOUT)), "rules");
		assertThat(booked.action()).isEqualTo(GuestAction.HANDLE_AUTOMATICALLY);
		assertThat(booked.extra()).isEqualTo(HotelExtra.NONE);
	}

	@Test
	void theRequestIsCutAndCleaned() {
		String cleaned = GuestRequestFacts.clean("line one\nline\u0000two " + "x".repeat(400));
		assertThat(cleaned).startsWith("line one line two").hasSize(GuestRequestFacts.MAX_REQUEST).doesNotContain("\n");
	}

	static GuestRequestFacts facts(String request, Set<HotelOption> booked) {
		return new GuestRequestFacts(request, RoomType.DOUBLE, 3, 2, booked);
	}
}
