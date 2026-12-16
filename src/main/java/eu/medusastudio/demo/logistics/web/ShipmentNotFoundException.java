package eu.medusastudio.demo.logistics.web;

public class ShipmentNotFoundException extends RuntimeException {

	public ShipmentNotFoundException(String id) {
		super("There is no demo shipment " + id + ". Shipments are deleted after 24 hours.");
	}
}
