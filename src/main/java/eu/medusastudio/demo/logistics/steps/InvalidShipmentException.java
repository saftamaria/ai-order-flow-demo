package eu.medusastudio.demo.logistics.steps;

/** A business-rule error in the shipment (an unknown country, a postcode in the wrong format...): HTTP 400. */
public class InvalidShipmentException extends RuntimeException {

	private final String field;

	public InvalidShipmentException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}
}
