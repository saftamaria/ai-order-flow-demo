package eu.medusastudio.demo.hotel.steps;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.hotel.ai.GuestAction;
import eu.medusastudio.demo.hotel.ai.GuestDecision;
import eu.medusastudio.demo.hotel.ai.RequestCategory;
import eu.medusastudio.demo.hotel.catalog.HotelOption;
import eu.medusastudio.demo.hotel.model.Booking;

/**
 * Step 9: the housekeeping plan for the stay, day by day. Clean and check the room before arrival, fresh towels every
 * second day, bed linen changed every third night on longer stays, a full clean on the day the guest leaves. A
 * request handled in step 7 shows up here too (a quiet room, an early check-in).
 */
@Component
public class HousekeepingPlanner {

	/** One task on one day. */
	public record Task(LocalDate day, String task) {
	}

	/** The room number: the floor of the room type, then a number from the booking. Courtyard rooms are even. */
	public String roomNumber(Booking b, GuestDecision d) {
		int n = Integer.parseInt(b.getId().replaceAll("\\D", "")) % b.getRoomType().rooms() + 1;
		boolean quiet = d != null && d.category() == RequestCategory.QUIET_ROOM && d.action() == GuestAction.HANDLE_AUTOMATICALLY;
		if (quiet && n % 2 == 1) {
			n = n == b.getRoomType().rooms() ? n - 1 : n + 1;
		}
		return b.getRoomType().floor() + String.format("%02d", n);
	}

	public List<Task> plan(Booking b, String room, GuestDecision d) {
		List<Task> tasks = new ArrayList<>();
		boolean early = d != null && d.category() == RequestCategory.EARLY_CHECK_IN && d.action() == GuestAction.HANDLE_AUTOMATICALLY;
		tasks.add(new Task(b.getCheckIn(), (early ? "First room of the day: " : "") + "clean and check room " + room
				+ ", make up " + b.getRoomType().beds() + (b.getRoomType().beds() == 1 ? " bed" : " beds") + ", "
				+ b.getGuests() * 2 + " towels, " + b.getGuests() + " toiletry kits, ready by " + (early ? "11:00" : "15:00")));
		for (int i = 1; i < b.getNights(); i++) {
			LocalDate day = b.getCheckIn().plusDays(i);
			if (i % 3 == 0) {
				tasks.add(new Task(day, "Room " + room + ": change the bed linen and the towels"));
			}
			else if (i % 2 == 0) {
				tasks.add(new Task(day, "Room " + room + ": fresh towels, refill toiletries"));
			}
			else {
				tasks.add(new Task(day, "Room " + room + ": tidy up, empty the bins"));
			}
		}
		tasks.add(new Task(b.getCheckOut(), "Departure clean of room " + room + " after "
				+ (b.getOptions().contains(HotelOption.LATE_CHECKOUT) ? "14:00 (late check-out)" : "11:00")
				+ ", linen to the laundry"));
		return tasks;
	}

	public static Map<String, Object> asData(List<Task> tasks) {
		Map<String, Object> m = new LinkedHashMap<>();
		tasks.forEach(t -> m.merge(t.day().toString(), t.task(), (a, c) -> a + "; " + c));
		return m;
	}
}
