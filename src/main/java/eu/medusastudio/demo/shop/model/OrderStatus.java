package eu.medusastudio.demo.shop.model;

/** The order's state machine: every step moves the order to its next status. */
public enum OrderStatus {
	RECEIVED, VALIDATED, STOCK_CHECKED, DECIDED, PAID, RESERVED, PICKED, SHIPPED, NOTIFIED, COMPLETED, ON_HOLD
}
