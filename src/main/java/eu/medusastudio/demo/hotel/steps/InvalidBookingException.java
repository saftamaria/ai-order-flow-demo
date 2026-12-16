package eu.medusastudio.demo.hotel.steps;

/** A business-rule error in a booking (an unknown room, a date in the past, too many guests): HTTP 400. */
public class InvalidBookingException extends RuntimeException {

	private final String field;

	public InvalidBookingException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}
}
