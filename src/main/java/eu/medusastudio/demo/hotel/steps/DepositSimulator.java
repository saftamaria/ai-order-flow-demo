package eu.medusastudio.demo.hotel.steps;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.hotel.ai.GuestDecision;
import eu.medusastudio.demo.hotel.catalog.HotelMoney;
import eu.medusastudio.demo.hotel.model.Booking;

/**
 * Step 8. A real hotel would ask a payment provider to authorise 30% of the stay and send the confirmation e-mail.
 * Here nothing is charged, ever, and the e-mail is only written.
 */
@Component
public class DepositSimulator {

	public static final BigDecimal DEPOSIT_PERCENT = new BigDecimal("30");
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.UK);

	public long depositFor(long stayTotalCents) {
		return HotelMoney.percentOf(stayTotalCents, DEPOSIT_PERCENT);
	}

	public Map<String, Object> take(Booking b, long depositCents) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("stayTotal", HotelMoney.euro(b.getStayTotalCents()));
		data.put("deposit", HotelMoney.euro(depositCents) + " (30%)");
		data.put("charged", HotelMoney.euro(0));
		data.put("paidBy", "nobody: it is a demo");
		data.put("authorisation", "DEMO-DEP-" + b.getId().replace("BOOK-", ""));
		return data;
	}

	/** The confirmation e-mail. Its request line comes from the four enums of step 7, never from model text. */
	public Map<String, Object> confirmation(Booking b, GuestDecision d, long depositCents) {
		List<String> lines = new ArrayList<>();
		lines.add(d.language().thanks() + ", " + b.getGuestName() + "!");
		lines.add("Your " + b.getRoomType().label().toLowerCase() + " is booked from " + DAY.format(b.getCheckIn())
				+ " to " + DAY.format(b.getCheckOut()) + ", " + b.getNights() + (b.getNights() == 1 ? " night" : " nights")
				+ " for " + b.getGuests() + (b.getGuests() == 1 ? " guest." : " guests."));
		lines.add("Deposit received: " + HotelMoney.euro(depositCents) + ". The rest is paid at check-out.");
		lines.add(switch (d.action()) {
			case HANDLE_AUTOMATICALLY -> "Your request is noted: " + d.category().words() + ".";
			case OFFER_EXTRA -> "Would you like " + d.extra().words() + "? Reply YES and we add it.";
			case FRONT_DESK -> "Our front desk will contact you about your request before you arrive.";
		});
		lines.add("Check-in from 15:00, check-out by 11:00.");
		Map<String, Object> mail = new LinkedHashMap<>();
		mail.put("to", "the guest (no address in the demo)");
		mail.put("subject", "Your stay at the Fjord demo hotel, " + DAY.format(b.getCheckIn()));
		mail.put("lines", lines);
		mail.put("sent", false);
		return mail;
	}
}
