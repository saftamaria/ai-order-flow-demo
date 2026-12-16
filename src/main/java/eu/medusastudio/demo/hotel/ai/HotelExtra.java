package eu.medusastudio.demo.hotel.ai;

import java.util.Optional;

import eu.medusastudio.demo.hotel.catalog.HotelOption;

/** The extras the agent may offer. Three are options of the booking form; the cake is offered only here. */
public enum HotelExtra {

	LATE_CHECKOUT("a late check-out until 14:00 (€25)", HotelOption.LATE_CHECKOUT),
	BREAKFAST("breakfast (€16 per person, per night)", HotelOption.BREAKFAST),
	SPA("spa access (€35 per person)", HotelOption.SPA),
	CELEBRATION_CAKE("a celebration cake in the room (€18)", null),
	NONE("nothing", null);

	private final String words;
	private final HotelOption option;

	HotelExtra(String words, HotelOption option) {
		this.words = words;
		this.option = option;
	}

	public String words() {
		return words;
	}

	/** The booking-form option this extra is, if it is one: an option the guest already ticked is not offered again. */
	public Optional<HotelOption> option() {
		return Optional.ofNullable(option);
	}
}
