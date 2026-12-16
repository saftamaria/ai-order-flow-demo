package eu.medusastudio.demo.hotel.steps;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.hotel.catalog.Channel;
import eu.medusastudio.demo.hotel.catalog.HotelMoney;
import eu.medusastudio.demo.hotel.model.Booking;

/**
 * Step 10, fast-forwarded to the morning the guest leaves: the final invoice (the stay, minus the deposit), the
 * balance paid at the desk, and the review request sent the day after. Simulated: no invoice is issued, nothing is
 * paid and nothing is sent.
 */
@Component
public class CheckoutSimulator {

	public Map<String, Object> settle(Booking b, StayPricer.Quote quote) {
		List<String> lines = new ArrayList<>();
		for (StayPricer.Line l : quote.all()) {
			lines.add(l.label() + (l.units() > 1 ? " × " + l.units() : "") + ": " + HotelMoney.euro(l.totalCents()));
		}
		Map<String, Object> invoice = new LinkedHashMap<>();
		invoice.put("number", "DEMO-INV-" + b.getId().replace("BOOK-", ""));
		invoice.put("room", b.getRoomNumber());
		invoice.put("lines", lines);
		invoice.put("total", HotelMoney.euro(b.getStayTotalCents()));
		invoice.put("cityTaxIncluded", HotelMoney.euro(b.getCityTaxCents()));
		invoice.put("depositPaid", HotelMoney.euro(b.getDepositCents()));
		invoice.put("paidAtCheckOut", HotelMoney.euro(b.getStayTotalCents() - b.getDepositCents()));

		Map<String, Object> review = new LinkedHashMap<>();
		review.put("sendOn", b.getCheckOut().plusDays(1).toString());
		review.put("by", b.getChannel() == Channel.WEBSITE ? "the hotel, by e-mail" : b.getChannel().label() + ", which asks its own guests");
		review.put("sent", false);

		Map<String, Object> data = new LinkedHashMap<>();
		data.put("checkOut", b.getCheckOut().toString());
		data.put("invoice", invoice);
		data.put("reviewRequest", review);
		return data;
	}
}
