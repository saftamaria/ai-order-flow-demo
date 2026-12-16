package eu.medusastudio.demo.logistics;

import eu.medusastudio.demo.core.pipeline.PipelineStep;

/**
 * The 11 steps of a cross-border shipment, in order: from the order on the store to the return the customer asks
 * for after delivery. Each step has its own class, so you can study them one at a time.
 */
public enum LogisticsStep implements PipelineStep {

	RECEIVED(1, "Order received", "ShipmentController.create()"),
	CHECKED(2, "Address and payment checked", "ShipmentValidator.validate()"),
	SAVED(3, "Saved", "ShipmentRepository.save()"),
	BATCH_RESERVED(4, "Batch reserved (FEFO)", "BatchService.reserveFefo()"),
	INVOICED(5, "Invoice with local VAT", "InvoiceService.invoice()"),
	HANDED_TO_3PL(6, "Handed to the 3PL", "ThirdPartyWarehouse.handOver()"),
	SHIPPED(7, "Shipped", "CarrierSimulator.ship()"),
	DELIVERED(8, "Delivered", "DeliverySimulator.deliver()"),
	RETURN_READ(9, "Return request read", "ReturnReader.read()"),
	AI_RETURNS(10, "AI returns agent", "ReturnsAgent.decide()"),
	COMPLETED(11, "Completed", "ReturnHandler.execute()");

	private final int number;
	private final String title;
	private final String javaClass;

	LogisticsStep(int number, String title, String javaClass) {
		this.number = number;
		this.title = title;
		this.javaClass = javaClass;
	}

	@Override
	public int number() {
		return number;
	}

	@Override
	public String title() {
		return title;
	}

	@Override
	public String javaClass() {
		return javaClass;
	}
}
