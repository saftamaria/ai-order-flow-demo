package eu.medusastudio.demo.hotel.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Money in the hotel demo: whole euro cents in a long, never a double. When a percentage is taken (a weekend
 * surcharge, a deposit, a commission) the sum is worked out with BigDecimal and rounded half up to the cent, the
 * way a person would round on paper.
 */
public final class HotelMoney {

	private static final BigDecimal HUNDRED = new BigDecimal("100");

	private HotelMoney() {
	}

	/** {@code percent} % of {@code cents}, rounded half up to a whole cent. */
	public static long percentOf(long cents, BigDecimal percent) {
		return BigDecimal.valueOf(cents).multiply(percent).divide(HUNDRED, 0, RoundingMode.HALF_UP).longValueExact();
	}

	public static String euro(long cents) {
		String sign = cents < 0 ? "-" : "";
		long abs = Math.abs(cents);
		return String.format(Locale.ROOT, "%s€%d.%02d", sign, abs / 100, abs % 100);
	}
}
