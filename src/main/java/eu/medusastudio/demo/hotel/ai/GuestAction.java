package eu.medusastudio.demo.hotel.ai;

/** What the guest agent may do with a special request (step 7). */
public enum GuestAction {
	/** The code can deal with it alone: a note in the booking system, a room on a quiet corridor, a parking space. */
	HANDLE_AUTOMATICALLY,
	/** A good moment to offer one of the hotel's extras (a cake for an anniversary, a late check-out). */
	OFFER_EXTRA,
	/** A person at the front desk takes it over. Allergies, accessibility and complaints always end up here. */
	FRONT_DESK
}
