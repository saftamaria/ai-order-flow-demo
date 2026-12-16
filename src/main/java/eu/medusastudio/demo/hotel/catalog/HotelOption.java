package eu.medusastudio.demo.hotel.catalog;

import java.util.Arrays;
import java.util.Optional;

/** The extras a guest can tick when booking, with their price in euro cents and what the price counts. */
public enum HotelOption {

	BREAKFAST("breakfast", "Breakfast", 1_600, Per.PERSON_NIGHT),
	PARKING("parking", "Parking space", 1_200, Per.NIGHT),
	LATE_CHECKOUT("late-checkout", "Late check-out (until 14:00)", 2_500, Per.STAY),
	SPA("spa", "Spa access", 3_500, Per.PERSON);

	/** What one unit of the price is. */
	public enum Per {
		PERSON_NIGHT("per person, per night"), NIGHT("per night"), STAY("per stay"), PERSON("per person");

		private final String words;

		Per(String words) {
			this.words = words;
		}

		public String words() {
			return words;
		}
	}

	private final String id;
	private final String label;
	private final long priceCents;
	private final Per per;

	HotelOption(String id, String label, long priceCents, Per per) {
		this.id = id;
		this.label = label;
		this.priceCents = priceCents;
		this.per = per;
	}

	public String id() {
		return id;
	}

	public String label() {
		return label;
	}

	public long priceCents() {
		return priceCents;
	}

	public Per per() {
		return per;
	}

	/** How many units of the price a stay uses, e.g. breakfast for 2 guests over 3 nights = 6. */
	public int units(int guests, int nights) {
		return switch (per) {
			case PERSON_NIGHT -> guests * nights;
			case NIGHT -> nights;
			case STAY -> 1;
			case PERSON -> guests;
		};
	}

	public static Optional<HotelOption> fromId(String id) {
		return Arrays.stream(values()).filter(o -> o.id.equals(id)).findFirst();
	}
}
