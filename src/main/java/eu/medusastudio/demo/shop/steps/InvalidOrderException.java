package eu.medusastudio.demo.shop.steps;

/** A business-rule error in the order (for example an unknown product): HTTP 400. */
public class InvalidOrderException extends RuntimeException {

	private final String field;

	public InvalidOrderException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}
}
