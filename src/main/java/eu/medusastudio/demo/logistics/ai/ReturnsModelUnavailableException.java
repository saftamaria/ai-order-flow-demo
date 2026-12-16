package eu.medusastudio.demo.logistics.ai;

/** The model gave no usable answer: no credentials, timeout, overload, refusal... The fixed rules take over. */
public class ReturnsModelUnavailableException extends RuntimeException {

	public ReturnsModelUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

	public ReturnsModelUnavailableException(String message) {
		super(message);
	}
}
