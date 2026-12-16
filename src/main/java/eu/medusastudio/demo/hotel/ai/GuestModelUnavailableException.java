package eu.medusastudio.demo.hotel.ai;

/** The model gave no usable answer: no credentials, timeout, overload, refusal... */
public class GuestModelUnavailableException extends RuntimeException {

	public GuestModelUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

	public GuestModelUnavailableException(String message) {
		super(message);
	}
}
