package eu.medusastudio.demo.hotel;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.hotel.catalog.RoomType;
import eu.medusastudio.demo.hotel.model.RoomNight;
import eu.medusastudio.demo.hotel.model.Supply;
import eu.medusastudio.demo.hotel.repository.BookingRepository;
import eu.medusastudio.demo.hotel.repository.RoomNightRepository;
import eu.medusastudio.demo.hotel.repository.SupplyRepository;
import eu.medusastudio.demo.hotel.steps.BookingValidator;
import eu.medusastudio.demo.hotel.steps.StayPricer;

/**
 * Opens the demo hotel at start-up: a room calendar for the next year, already partly booked by (imaginary) other
 * guests, and a store room of supplies. Every hour the calendar and the store room go back to that start, so the
 * demo never fills up for good, and old bookings are forgotten.
 */
@Component
public class HotelData implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(HotelData.class);

	private final RoomNightRepository nights;
	private final SupplyRepository supplies;
	private final BookingRepository bookings;
	private final DemoProperties props;
	private final Clock clock;

	public HotelData(RoomNightRepository nights, SupplyRepository supplies, BookingRepository bookings,
			DemoProperties props, Clock clock) {
		this.nights = nights;
		this.supplies = supplies;
		this.bookings = bookings;
		this.props = props;
		this.clock = clock;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		if (supplies.count() == 0) {
			supplies.save(new Supply("towels", "Bath towels", 400, 150, "the laundry"));
			supplies.save(new Supply("linen", "Bed linen sets", 120, 40, "the laundry"));
			supplies.save(new Supply("toiletries", "Toiletry kits", 200, 60, "the supplier"));
			supplies.save(new Supply("breakfast", "Breakfast places", 300, 80, "the kitchen"));
		}
		int added = openCalendar();
		if (added > 0) {
			log.info("Demo hotel open: {} room nights in the calendar", added);
		}
	}

	/** Adds the nights from tomorrow to a year and a week ahead that are not in the calendar yet. */
	int openCalendar() {
		LocalDate from = LocalDate.now(clock).plusDays(1);
		LocalDate last = nights.lastNight().map(d -> d.plusDays(1)).orElse(from);
		if (last.isBefore(from)) {
			last = from;
		}
		LocalDate to = LocalDate.now(clock).plusDays(BookingValidator.BOOKABLE_DAYS + 8);
		List<RoomNight> rows = new ArrayList<>();
		for (LocalDate d = last; d.isBefore(to); d = d.plusDays(1)) {
			for (RoomType t : RoomType.values()) {
				rows.add(new RoomNight(t, d, seededLeft(t, d)));
			}
		}
		nights.saveAll(rows);
		return rows.size();
	}

	/**
	 * How many rooms other guests left free on a night: busier at weekends, a fixed pattern (the same every time the
	 * demo starts). The four family suites are often down to one, and some weekend nights are full, so the waiting
	 * list can be seen too.
	 */
	static int seededLeft(RoomType t, LocalDate d) {
		long h = Math.floorMod(d.toEpochDay() * 7919 + t.ordinal() * 104729, 97);
		double busy = 0.45 + (StayPricer.isWeekend(d) ? 0.3 : 0) + h / 97.0 * 0.3;
		int booked = (int) Math.round(t.rooms() * Math.min(busy, 1.0));
		return Math.max(0, t.rooms() - booked);
	}

	/** Every hour: the calendar and the store room as they were at the start, and the next day added. */
	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1H")
	@Transactional
	public void reset() {
		nights.resetAll();
		supplies.restockAll();
		nights.deleteBefore(LocalDate.now(clock));
		openCalendar();
	}

	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1H")
	public void forgetOldBookings() {
		int removed = bookings.deleteOlderThan(clock.instant().minus(props.window()));
		if (removed > 0) {
			log.info("Removed {} expired demo bookings", removed);
		}
	}
}
