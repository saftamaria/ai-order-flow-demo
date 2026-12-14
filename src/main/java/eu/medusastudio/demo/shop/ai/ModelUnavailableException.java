package eu.medusastudio.demo.shop.ai;

/** The model gave no usable answer: switched off, no credentials, timeout, overload, refusal... */
public class ModelUnavailableException extends RuntimeException {

	public ModelUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

	public ModelUnavailableException(String message) {
		super(message);
	}
}
