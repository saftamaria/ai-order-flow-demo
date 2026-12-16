package eu.medusastudio.demo.hotel.web;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import eu.medusastudio.demo.hotel.catalog.Channel;
import eu.medusastudio.demo.hotel.catalog.HotelOption;
import eu.medusastudio.demo.hotel.catalog.RoomType;
import eu.medusastudio.demo.hotel.model.RoomNight;
import eu.medusastudio.demo.hotel.steps.AvailabilityService;
import eu.medusastudio.demo.hotel.steps.BookingValidator;
import eu.medusastudio.demo.hotel.steps.StayPricer;

/** Everything the booking form shows: rooms, prices, options, channels and the rooms left for the next weeks. */
@RestController
public class HotelCatalogController {

	/** How many nights the form's calendar shows, starting tomorrow. */
	static final int CALENDAR_DAYS = 28;

	public record RoomView(String id, String name, int capacity, int beds, long rateCents, long weekendRateCents, int rooms) {
	}

	public record OptionView(String id, String name, long priceCents, String per) {
	}

	public record ChannelView(String id, String name, String commissionPercent) {
	}

	public record Night(String date, boolean weekend, Map<String, Integer> left) {
	}

	public record Catalog(String hotel, int totalRooms, List<RoomView> rooms, List<OptionView> options,
			List<ChannelView> channels, long cityTaxCents, String firstCheckIn, String lastCheckIn, List<Night> calendar) {
	}

	private final AvailabilityService availability;
	private final Clock clock;

	public HotelCatalogController(AvailabilityService availability, Clock clock) {
		this.availability = availability;
		this.clock = clock;
	}

	@GetMapping("/api/hotel/catalog")
	public Catalog catalog() {
		LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
		List<RoomView> rooms = Arrays.stream(RoomType.values()).map(t -> new RoomView(t.id(), t.label(), t.capacity(),
				t.beds(), t.nightlyRateCents(), StayPricer.rateFor(t, nextFriday(tomorrow)), t.rooms())).toList();
		List<OptionView> options = Arrays.stream(HotelOption.values())
				.map(o -> new OptionView(o.id(), o.label(), o.priceCents(), o.per().words())).toList();
		List<ChannelView> channels = Arrays.stream(Channel.values())
				.map(c -> new ChannelView(c.id(), c.label(), c.commissionPercent().toPlainString())).toList();

		Map<LocalDate, Map<String, Integer>> byNight = new LinkedHashMap<>();
		for (RoomNight n : availability.calendar(tomorrow, CALENDAR_DAYS)) {
			byNight.computeIfAbsent(n.getNight(), d -> new LinkedHashMap<>()).put(n.getRoomType().id(), n.getRoomsLeft());
		}
		List<Night> calendar = byNight.entrySet().stream()
				.map(e -> new Night(e.getKey().toString(), StayPricer.isWeekend(e.getKey()), e.getValue())).toList();
		int total = Arrays.stream(RoomType.values()).mapToInt(RoomType::rooms).sum();
		return new Catalog("Fjord demo hotel", total, rooms, options, channels, StayPricer.CITY_TAX_CENTS,
				tomorrow.toString(), LocalDate.now(clock).plusDays(BookingValidator.BOOKABLE_DAYS).toString(), calendar);
	}

	private static LocalDate nextFriday(LocalDate from) {
		LocalDate d = from;
		while (!StayPricer.isWeekend(d)) {
			d = d.plusDays(1);
		}
		return d;
	}
}
