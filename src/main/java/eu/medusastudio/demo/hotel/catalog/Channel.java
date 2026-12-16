package eu.medusastudio.demo.hotel.catalog;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

/**
 * Where a booking comes from. The hotel sells the same rooms on its own website and on two booking sites; a booking
 * site keeps a commission. The percentages are illustrative, not the real terms of any company.
 */
public enum Channel {

	WEBSITE("website", "Hotel website", new BigDecimal("0")),
	BOOKING("booking", "Booking.com", new BigDecimal("15")),
	EXPEDIA("expedia", "Expedia", new BigDecimal("18"));

	private final String id;
	private final String label;
	private final BigDecimal commissionPercent;

	Channel(String id, String label, BigDecimal commissionPercent) {
		this.id = id;
		this.label = label;
		this.commissionPercent = commissionPercent;
	}

	public String id() {
		return id;
	}

	public String label() {
		return label;
	}

	/** The share of the room revenue the channel keeps, in percent (illustrative). */
	public BigDecimal commissionPercent() {
		return commissionPercent;
	}

	public static Optional<Channel> fromId(String id) {
		return Arrays.stream(values()).filter(c -> c.id.equals(id)).findFirst();
	}
}
