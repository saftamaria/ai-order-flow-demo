package eu.medusastudio.demo.shop;

import java.util.Locale;

/** Money is kept in cents (whole numbers) and only formatted for display. */
public final class Money {

	private Money() {
	}

	public static String euro(long cents) {
		return String.format(Locale.ROOT, "€%d.%02d", cents / 100, cents % 100);
	}
}
