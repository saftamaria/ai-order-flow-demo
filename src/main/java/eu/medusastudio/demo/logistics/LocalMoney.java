package eu.medusastudio.demo.logistics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Money is kept in minor units (cents, pence, bani, grosze) as whole numbers and only formatted for display.
 * Conversions and VAT use BigDecimal and round half up, once, to a whole minor unit.
 */
public final class LocalMoney {

	private LocalMoney() {
	}

	/** Euro cents to the local currency's minor units, at the destination's (illustrative) rate. */
	public static long fromEuroCents(long euroCents, Destination d) {
		return BigDecimal.valueOf(euroCents).multiply(d.perEuro()).setScale(0, RoundingMode.HALF_UP).longValueExact();
	}

	/** {@code rate} of {@code minor}, rounded half up to a whole minor unit. */
	public static long percentOf(long minor, BigDecimal rate) {
		return BigDecimal.valueOf(minor).multiply(rate).setScale(0, RoundingMode.HALF_UP).longValueExact();
	}

	public static String format(long minor, String currency) {
		String amount = String.format(Locale.ROOT, "%s%d.%02d", minor < 0 ? "-" : "", Math.abs(minor) / 100, Math.abs(minor) % 100);
		return switch (currency) {
			case "GBP" -> "£" + amount;
			case "EUR" -> "€" + amount;
			case "RON" -> amount + " lei";
			case "PLN" -> amount + " zł";
			default -> amount + " " + currency;
		};
	}
}
