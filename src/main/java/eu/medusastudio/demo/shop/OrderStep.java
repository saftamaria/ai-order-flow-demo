package eu.medusastudio.demo.shop;

import eu.medusastudio.demo.core.pipeline.PipelineStep;

/** The 11 steps of an order, in order. Each has its own class, so you can study them one at a time. */
public enum OrderStep implements PipelineStep {

	RECEIVED(1, "Order received", "OrderController.create()"),
	VALIDATED(2, "Validated", "OrderValidator.validate()"),
	SAVED(3, "Saved", "OrderRepository.save()"),
	STOCK_CHECK(4, "Stock check", "StockService.check()"),
	AI_DECISION(5, "AI agent decision", "AiDecisionAgent.decide()"),
	PAYMENT(6, "Simulated payment", "PaymentSimulator.authorise()"),
	STOCK_RESERVED(7, "Stock reserved", "StockService.reserve()"),
	WAREHOUSE(8, "Warehouse", "FulfilmentService.pickList()"),
	SHIPPING(9, "Shipping", "ShippingSimulator.createLabel()"),
	NOTIFICATION(10, "Customer notified", "NotificationSimulator.compose()"),
	COMPLETED(11, "Completed", "OrderPipeline.finish()");

	private final int number;
	private final String title;
	private final String javaClass;

	OrderStep(int number, String title, String javaClass) {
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
