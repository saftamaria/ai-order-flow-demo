package eu.medusastudio.demo.hotel.steps;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.hotel.catalog.Channel;
import eu.medusastudio.demo.hotel.catalog.HotelOption;
import eu.medusastudio.demo.hotel.catalog.RoomType;
import eu.medusastudio.demo.hotel.web.BookingRequest;

/**
 * Step 2. The simple checks (1 to 7 nights, a name, a request of at most 280 characters) are annotations on
 * BookingRequest and run before the controller. Here come the checks that need the hotel's own data: does the room
 * type exist, is the date bookable, do the guests fit in the room?
 */
@Component
public class BookingValidator {

	/** Bookings open from tomorrow up to this many days ahead. */
	public static final int BOOKABLE_DAYS = 365;

	public record Valid(RoomType roomType, LocalDate checkIn, Set<HotelOption> options, Channel channel) {
	}

	private final Clock clock;

	public BookingValidator(Clock clock) {
		this.clock = clock;
	}

	public Valid validate(BookingRequest r) {
		RoomType type = RoomType.fromId(r.roomType())
				.orElseThrow(() -> new InvalidBookingException("roomType", "Choose one of the hotel's rooms."));
		LocalDate checkIn;
		try {
			checkIn = LocalDate.parse(r.checkIn());
		}
		catch (DateTimeParseException e) {
			throw new InvalidBookingException("checkIn", "Pick an arrival date.");
		}
		LocalDate today = LocalDate.now(clock);
		if (!checkIn.isAfter(today)) {
			throw new InvalidBookingException("checkIn", "The arrival date must be tomorrow or later.");
		}
		if (checkIn.isAfter(today.plusDays(BOOKABLE_DAYS))) {
			throw new InvalidBookingException("checkIn", "The demo hotel takes bookings up to a year ahead.");
		}
		if (r.guests() > type.capacity()) {
			throw new InvalidBookingException("guests", "A " + type.label().toLowerCase() + " sleeps at most "
					+ type.capacity() + (type.capacity() == 1 ? " guest." : " guests."));
		}
		Set<HotelOption> options = EnumSet.noneOf(HotelOption.class);
		for (String id : r.options() == null ? List.<String>of() : r.options()) {
			options.add(HotelOption.fromId(id)
					.orElseThrow(() -> new InvalidBookingException("options", "One of the options does not exist.")));
		}
		Channel channel = Channel.fromId(r.channel())
				.orElseThrow(() -> new InvalidBookingException("channel", "Choose where the booking comes from."));
		return new Valid(type, checkIn, options, channel);
	}
}
