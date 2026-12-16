package eu.medusastudio.demo.hotel.steps;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.hotel.catalog.HotelMoney;
import eu.medusastudio.demo.hotel.model.Booking;
import eu.medusastudio.demo.hotel.repository.BookingRepository;

/**
 * Step 11: what the booking leaves the hotel, and the revenue by channel. The city tax is not revenue (it goes to the
 * city); a booking site keeps its commission on the rest. The commission is a percentage, so BigDecimal, half up.
 */
@Component
public class RevenueReport {

	public record Revenue(long roomRevenueCents, long commissionCents, long netCents) {
	}

	private final BookingRepository bookings;
	private final DemoProperties props;
	private final Clock clock;

	public RevenueReport(BookingRepository bookings, DemoProperties props, Clock clock) {
		this.bookings = bookings;
		this.props = props;
		this.clock = clock;
	}

	public Revenue of(Booking b) {
		long revenue = b.getStayTotalCents() - b.getCityTaxCents();
		long commission = HotelMoney.percentOf(revenue, b.getChannel().commissionPercent());
		return new Revenue(revenue, commission, revenue - commission);
	}

	/** Every finished demo booking of the last 24 hours, added up per channel by one GROUP BY query. */
	public Map<String, Object> byChannel() {
		Map<String, Object> report = new LinkedHashMap<>();
		for (BookingRepository.ChannelRevenue r : bookings.revenueByChannel(clock.instant().minus(props.window()))) {
			report.put(r.channel().label(), r.bookings() + (r.bookings() == 1 ? " booking, " : " bookings, ")
					+ HotelMoney.euro(r.netRevenueCents()) + " kept after " + HotelMoney.euro(r.commissionCents()) + " commission");
		}
		return report;
	}
}
