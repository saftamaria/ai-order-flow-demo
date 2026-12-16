package eu.medusastudio.demo.hotel;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.pipeline.EventHub;
import eu.medusastudio.demo.core.pipeline.StepEvent;
import eu.medusastudio.demo.core.pipeline.StepStatus;
import eu.medusastudio.demo.hotel.catalog.RoomType;
import eu.medusastudio.demo.hotel.model.BookingStatus;
import eu.medusastudio.demo.hotel.repository.BookingRepository;
import eu.medusastudio.demo.hotel.steps.AvailabilityService;
import eu.medusastudio.demo.hotel.steps.AvailabilityService.NightFullException;
import eu.medusastudio.demo.hotel.web.BookingRequest;

@SpringBootTest
class BookingPipelineTest {

	@Autowired
	BookingService service;

	@Autowired
	EventHub hub;

	@Autowired
	BookingRepository bookings;

	@Autowired
	AvailabilityService availability;

	@Autowired
	HotelData hotelData;

	private int ip = 0;

	@BeforeEach
	void openHotel() {
		hotelData.reset();
	}

	private List<StepEvent> runToEnd(BookingRequest r) throws InterruptedException {
		String id = service.place(r, "hotel-pipeline-test-" + (ip++) + "-" + System.nanoTime()).bookingId();
		for (int i = 0; i < 250; i++) {
			List<StepEvent> events = hub.eventsOf(id);
			if (!events.isEmpty() && events.get(events.size() - 1).isFinal()) {
				return events;
			}
			Thread.sleep(20);
		}
		throw new AssertionError("The pipeline did not finish");
	}

	private static StepEvent last(List<StepEvent> events, int step) {
		return events.stream().filter(e -> e.step() == step && e.status() != StepStatus.RUNNING).reduce((a, b) -> b)
				.orElseThrow();
	}

	private static BookingRequest request(String checkIn, String room, int guests, List<String> options, String text) {
		return new BookingRequest(room, checkIn, 3, guests, options, "booking", "Jo Demo", text);
	}

	@Test
	void aGermanAnniversaryRunsAllElevenStepsAndIsOfferedACake() throws Exception {
		String monday = BookingApiTest.quietMonday(4);
		List<StepEvent> events = runToEnd(request(monday, "double", 2, List.of("breakfast"),
				"Wir feiern unseren Hochzeitstag. Ist eine kleine Überraschung möglich?"));

		assertThat(events.stream().filter(e -> e.status() != StepStatus.RUNNING).map(StepEvent::step))
				.containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11);
		assertThat(last(events, 4).status()).isEqualTo(StepStatus.DONE);
		StepEvent ai = last(events, 7);
		assertThat(ai.aiMode()).isEqualTo(AiMode.SIMULATED);
		assertThat(ai.data()).containsEntry("category", "CELEBRATION").containsEntry("action", "OFFER_EXTRA")
				.containsEntry("extra", "CELEBRATION_CAKE").containsEntry("language", "de");
		assertThat(ai.explanation()).contains("celebration cake").contains("German");

		// Monday to Thursday: 3 × €129 + breakfast 2 × 3 × €16 + city tax 2 × 3 × €2.50 = €387 + €96 + €15 = €498
		assertThat(last(events, 6).data()).containsEntry("total", "€498.00");
		assertThat(last(events, 8).data()).containsEntry("deposit", "€149.40 (30%)");
		StepEvent done = last(events, 11);
		assertThat(done.status()).isEqualTo(StepStatus.DONE);
		// Room revenue €483 (no city tax), 15% Booking.com commission €72.45, the hotel keeps €410.55.
		assertThat(done.data()).containsEntry("netRevenue", "€410.55").containsEntry("status", "COMPLETED");
		assertThat(((Map<?, ?>) done.data().get("revenueByChannel")).containsKey("Booking.com")).isTrue();
		assertThat(bookings.findById(done.orderId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.COMPLETED);
	}

	@Test
	void aNutAllergyGoesToTheFrontDeskAndTheBookingStillCompletes() throws Exception {
		List<StepEvent> events = runToEnd(request(BookingApiTest.quietMonday(5), "family", 3, List.of(),
				"Mon fils est allergique aux noix, merci de prévenir la cuisine."));
		StepEvent ai = last(events, 7);
		assertThat(ai.status()).isEqualTo(StepStatus.WARNING);
		assertThat(ai.data()).containsEntry("action", "FRONT_DESK").containsEntry("language", "fr");
		assertThat(last(events, 11).explanation()).contains("front desk");
	}

	@Test
	void whenEveryRoomIsFullTheBookingGoesOnTheWaitingList() throws Exception {
		LocalDate night = LocalDate.parse(BookingApiTest.quietMonday(6)).plusDays(1);
		for (RoomType t : RoomType.values()) {
			try {
				for (int i = 0; i < 40; i++) {
					availability.block(t, night, 1);
				}
			}
			catch (NightFullException full) {
				// this room type is now full on that night
			}
		}
		List<StepEvent> events = runToEnd(request(night.minusDays(1).toString(), "single", 1, List.of(), "We arrive late"));

		assertThat(last(events, 4).status()).isEqualTo(StepStatus.WARNING);
		for (int step = 5; step <= 10; step++) {
			assertThat(last(events, step).status()).isEqualTo(StepStatus.SKIPPED);
		}
		assertThat(last(events, 11).data()).containsEntry("status", "WAITING_LIST");
		// The rollback gave back the first night of the stay: nothing is half-booked.
		assertThat(availability.left(RoomType.SINGLE, night.minusDays(1)).orElseThrow()).isPositive();
	}

	@Test
	void aFullRoomTypeIsSwappedForOneThatFits() throws Exception {
		LocalDate night = LocalDate.parse(BookingApiTest.quietMonday(7));
		try {
			for (int i = 0; i < 40; i++) {
				availability.block(RoomType.SINGLE, night, 1);
			}
		}
		catch (NightFullException full) {
			// no single room left that night
		}
		List<StepEvent> events = runToEnd(request(night.toString(), "single", 1, List.of(), "Quiet room please"));
		assertThat(last(events, 4).status()).isEqualTo(StepStatus.WARNING);
		assertThat(last(events, 4).data()).containsEntry("roomType", "Double room");
		assertThat(last(events, 11).status()).isEqualTo(StepStatus.DONE);
	}
}
