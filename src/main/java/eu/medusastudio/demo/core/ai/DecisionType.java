package eu.medusastudio.demo.core.ai;

/** What the agent may decide for an order. */
public enum DecisionType {
	/** Everything is in stock: go ahead. */
	APPROVE,
	/** In stock, and a matching product is suggested with it. */
	SUGGEST_BUNDLE,
	/** Only part is in stock: ship that now, the rest when it is restocked. */
	SPLIT_SHIPMENT,
	/** Nothing in stock: take the order, ship it after restocking. */
	BACKORDER,
	/** Unusual order (a business-size quantity): a person checks it before payment. */
	MANUAL_REVIEW
}
