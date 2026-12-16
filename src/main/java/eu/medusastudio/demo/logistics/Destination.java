package eu.medusastudio.demo.logistics;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The countries the demo store ships to, with what the invoice and the carrier need to know about each one.
 *
 * The VAT rates and exchange rates are illustrative settings, fixed in code: in a real business an accountant
 * keeps them up to date (VAT rates change, and exchange rates change every day).
 */
public enum Destination {

	UK("United Kingdom", "GBP", "0.85", "0.20", false, 4,
			"[A-Z]{1,2}[0-9][A-Z0-9]? ?[0-9][A-Z]{2}", "SW1A 1AA", "a UK postcode, like SW1A 1AA"),
	DE("Germany", "EUR", "1", "0.19", true, 2, "[0-9]{5}", "10115", "5 digits, like 10115"),
	FR("France", "EUR", "1", "0.20", true, 3, "[0-9]{5}", "75001", "5 digits, like 75001"),
	IT("Italy", "EUR", "1", "0.22", true, 3, "[0-9]{5}", "00184", "5 digits, like 00184"),
	ES("Spain", "EUR", "1", "0.21", true, 3, "[0-9]{5}", "28013", "5 digits, like 28013"),
	NL("Netherlands", "EUR", "1", "0.21", true, 1, "[0-9]{4} ?[A-Z]{2}", "1012 AB", "4 digits and 2 letters, like 1012 AB"),
	IE("Ireland", "EUR", "1", "0.23", true, 3, "[A-Z][0-9][0-9W] ?[A-Z0-9]{4}", "D02 X285", "an Eircode, like D02 X285"),
	RO("Romania", "RON", "5.00", "0.21", true, 3, "[0-9]{6}", "010011", "6 digits, like 010011"),
	PL("Poland", "PLN", "4.25", "0.23", true, 3, "[0-9]{2}-[0-9]{3}", "00-001", "2 digits, a hyphen and 3 digits, like 00-001");

	private final String countryName;
	private final String currency;
	private final BigDecimal perEuro;
	private final BigDecimal vatRate;
	private final boolean inEu;
	private final int deliveryDays;
	private final Pattern postcode;
	private final String postcodeExample;
	private final String postcodeHint;

	Destination(String countryName, String currency, String perEuro, String vatRate, boolean inEu, int deliveryDays,
			String postcode, String postcodeExample, String postcodeHint) {
		this.countryName = countryName;
		this.currency = currency;
		this.perEuro = new BigDecimal(perEuro);
		this.vatRate = new BigDecimal(vatRate);
		this.inEu = inEu;
		this.deliveryDays = deliveryDays;
		this.postcode = Pattern.compile(postcode, Pattern.CASE_INSENSITIVE);
		this.postcodeExample = postcodeExample;
		this.postcodeHint = postcodeHint;
	}

	public static Optional<Destination> fromCode(String code) {
		return Arrays.stream(values()).filter(d -> d.name().equalsIgnoreCase(code == null ? "" : code.strip())).findFirst();
	}

	public boolean acceptsPostcode(String value) {
		return value != null && postcode.matcher(value.strip()).matches();
	}

	public String countryName() {
		return countryName;
	}

	/** ISO 4217 code: GBP, EUR, RON, PLN. */
	public String currency() {
		return currency;
	}

	/** How many units of the local currency one euro buys (illustrative, fixed). */
	public BigDecimal perEuro() {
		return perEuro;
	}

	/** The standard VAT rate as a fraction, e.g. 0.19 (illustrative). */
	public BigDecimal vatRate() {
		return vatRate;
	}

	public int vatPercent() {
		return vatRate.movePointRight(2).intValue();
	}

	public boolean inEu() {
		return inEu;
	}

	/** Working days the demo carrier needs from the 3PL warehouse (in the Netherlands). */
	public int deliveryDays() {
		return deliveryDays;
	}

	public String postcodeExample() {
		return postcodeExample;
	}

	public String postcodeHint() {
		return postcodeHint;
	}

	/** Which store front sells to this country. */
	public String store() {
		return inEu ? "EU store" : "UK store";
	}
}
