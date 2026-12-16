package eu.medusastudio.demo.hotel.steps;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.hotel.catalog.HotelMoney;
import eu.medusastudio.demo.hotel.catalog.HotelOption;
import eu.medusastudio.demo.hotel.catalog.RoomType;

/**
 * Step 6: what the stay costs. Night by night (Friday and Saturday nights cost 20% more), then the options, then
 * the city tax, which the hotel collects for the city and passes on. All in whole cents; the 20% is worked out with
 * BigDecimal and rounded half up.
 */
@Component
public class StayPricer {

	public static final BigDecimal WEEKEND_SURCHARGE_PERCENT = new BigDecimal("20");
	/** Per person, per night. Illustrative, like everything in the demo hotel. */
	public static final long CITY_TAX_CENTS = 250;

	/** One line of the bill. */
	public record Line(String label, int units, long unitCents, long totalCents) {
	}

	public record Quote(List<Line> nights, List<Line> options, Line cityTax, long roomCents, long optionsCents, long totalCents) {

		public List<Line> all() {
			List<Line> all = new ArrayList<>(nights);
			all.addAll(options);
			all.add(cityTax);
			return all;
		}
	}

	public Quote price(RoomType type, LocalDate checkIn, int nights, int guests, Set<HotelOption> options) {
		List<Line> nightLines = new ArrayList<>();
		long room = 0;
		for (int i = 0; i < nights; i++) {
			LocalDate night = checkIn.plusDays(i);
			long rate = rateFor(type, night);
			room += rate;
			nightLines.add(new Line("Night of " + night + (isWeekend(night) ? " (weekend)" : ""), 1, rate, rate));
		}
		List<Line> optionLines = new ArrayList<>();
		long extras = 0;
		for (HotelOption o : options) {
			int units = o.units(guests, nights);
			long total = units * o.priceCents();
			extras += total;
			optionLines.add(new Line(o.label() + ", " + o.per().words(), units, o.priceCents(), total));
		}
		int personNights = guests * nights;
		Line tax = new Line("City tax, per person, per night", personNights, CITY_TAX_CENTS, personNights * CITY_TAX_CENTS);
		return new Quote(nightLines, optionLines, tax, room, extras, room + extras + tax.totalCents());
	}

	/** The rate of one night: the room's rate, plus 20% on Friday and Saturday nights. */
	public static long rateFor(RoomType type, LocalDate night) {
		long base = type.nightlyRateCents();
		return isWeekend(night) ? base + HotelMoney.percentOf(base, WEEKEND_SURCHARGE_PERCENT) : base;
	}

	public static boolean isWeekend(LocalDate night) {
		return night.getDayOfWeek() == DayOfWeek.FRIDAY || night.getDayOfWeek() == DayOfWeek.SATURDAY;
	}
}
