package eu.medusastudio.demo.core.pipeline;

/**
 * One of the 11 steps of a demo (an order, a shipment, a booking). Each demo lists its steps in an enum that
 * implements this, so the shared StepPublisher can report any of them. Every demo has exactly 11 steps: the
 * browser draws 11 dots and step 11 closes the live stream (StepEvent.isFinal).
 */
public interface PipelineStep {

	/** 1 to 11. */
	int number();

	/** The enum constant's name, e.g. STOCK_CHECK. */
	String name();

	/** Short title for the panel, e.g. "Stock check". */
	String title();

	/** The Java class and method that does the work, e.g. "StockService.check()". */
	String javaClass();
}
