package eu.medusastudio.demo.logistics.model;

/** Where a shipment is. WITH_A_PERSON and ON_HOLD stop the automatic flow. */
public enum ShipmentStatus {
	RECEIVED, RESERVED, INVOICED, AT_3PL, SHIPPED, DELIVERED, RETURN_REQUESTED, RETURN_DECIDED, COMPLETED,
	WITH_A_PERSON, ON_HOLD
}
