package eu.medusastudio.demo.hotel.catalog;

import java.util.Arrays;
import java.util.Optional;

/**
 * The three kinds of room of the (fictional) Fjord demo hotel: 10 + 26 + 4 = 40 rooms. The prices are fixed here,
 * in euro cents; how many rooms are still free on each night lives in the database (table room_nights).
 */
public enum RoomType {

	SINGLE("single", "Single room", 1, 1, 8_900, 10, "1"),
	DOUBLE("double", "Double room", 2, 1, 12_900, 26, "2"),
	FAMILY("family", "Family suite", 4, 2, 21_900, 4, "4");

	private final String id;
	private final String label;
	private final int capacity;
	private final int beds;
	private final long nightlyRateCents;
	private final int rooms;
	private final String floor;

	RoomType(String id, String label, int capacity, int beds, long nightlyRateCents, int rooms, String floor) {
		this.id = id;
		this.label = label;
		this.capacity = capacity;
		this.beds = beds;
		this.nightlyRateCents = nightlyRateCents;
		this.rooms = rooms;
		this.floor = floor;
	}

	/** The id used in the JSON, e.g. "double". */
	public String id() {
		return id;
	}

	public String label() {
		return label;
	}

	/** The most guests the room sleeps. */
	public int capacity() {
		return capacity;
	}

	/** Beds to make up: one set of bed linen each. */
	public int beds() {
		return beds;
	}

	/** The rate for a Sunday-to-Thursday night; Friday and Saturday nights cost more (see StayPricer). */
	public long nightlyRateCents() {
		return nightlyRateCents;
	}

	/** How many rooms of this kind the hotel has. */
	public int rooms() {
		return rooms;
	}

	/** The floor these rooms are on, the first digit of the room number. */
	public String floor() {
		return floor;
	}

	public static Optional<RoomType> fromId(String id) {
		return Arrays.stream(values()).filter(t -> t.id.equals(id)).findFirst();
	}
}
