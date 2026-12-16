package eu.medusastudio.demo.hotel.steps;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import eu.medusastudio.demo.hotel.catalog.RoomType;
import eu.medusastudio.demo.hotel.model.RoomNight;
import eu.medusastudio.demo.hotel.repository.RoomNightRepository;

/**
 * Step 4: blocks one room for every night of the stay. The hotel website, Booking.com and Expedia all sell from the
 * same row of the table room_nights (a channel manager in a real hotel), so one booking closes the room everywhere
 * at once and the last room cannot be sold twice.
 */
@Service
public class AvailabilityService {

	/** One night of the stay: how many rooms were free before and after. */
	public record NightBlocked(LocalDate night, int before, int after) {
	}

	/** The room type held and, night by night, how many rooms were free before and after. */
	public record Hold(RoomType roomType, List<NightBlocked> nights) {
	}

	private final RoomNightRepository rooms;

	public AvailabilityService(RoomNightRepository rooms) {
		this.rooms = rooms;
	}

	/**
	 * All the nights or none. @Transactional makes the guarded UPDATEs one unit of work: if night 3 of 4 is full,
	 * the exception rolls back nights 1 and 2 as well, so no half-booked stay is left behind.
	 */
	@Transactional
	public Hold block(RoomType type, LocalDate checkIn, int nights) {
		List<RoomNight> rows = rooms.nights(type, checkIn, checkIn.plusDays(nights));
		List<NightBlocked> done = new ArrayList<>();
		for (int i = 0; i < nights; i++) {
			LocalDate night = checkIn.plusDays(i);
			int before = rows.stream().filter(r -> r.getNight().equals(night)).findFirst().map(RoomNight::getRoomsLeft)
					.orElse(0);
			if (before == 0 || rooms.takeOne(type, night) == 0) {
				throw new NightFullException(type, night);
			}
			done.add(new NightBlocked(night, before, before - 1));
		}
		return new Hold(type, done);
	}

	/** The other room types big enough for the guests, cheapest first: what step 4 tries when the chosen one is full. */
	public List<RoomType> alternatives(RoomType full, int guests) {
		return Arrays.stream(RoomType.values()).filter(t -> t != full && t.capacity() >= guests)
				.sorted(Comparator.comparingLong(RoomType::nightlyRateCents)).toList();
	}

	/** The free rooms of each type for a run of nights, for the booking form's calendar. */
	@Transactional(readOnly = true)
	public List<RoomNight> calendar(LocalDate from, int days) {
		return rooms.allNights(from, from.plusDays(days));
	}

	@Transactional(readOnly = true)
	public Optional<Integer> left(RoomType type, LocalDate night) {
		return rooms.nights(type, night, night.plusDays(1)).stream().findFirst().map(RoomNight::getRoomsLeft);
	}

	/** Thrown inside block() to roll the whole stay back. */
	public static class NightFullException extends RuntimeException {

		private final transient RoomType type;
		private final LocalDate night;

		public NightFullException(RoomType type, LocalDate night) {
			super("No " + type.label().toLowerCase() + " left on " + night);
			this.type = type;
			this.night = night;
		}

		public RoomType getType() {
			return type;
		}

		public LocalDate getNight() {
			return night;
		}
	}
}
