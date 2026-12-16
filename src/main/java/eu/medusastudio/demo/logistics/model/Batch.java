package eu.medusastudio.demo.logistics.model;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * One production batch (lot) of a product: all its jars share an expiry date. Cosmetics are stored by batch so
 * the warehouse can ship the oldest first (FEFO) and, if a batch is ever recalled, find every jar of it.
 */
@Entity
@Table(name = "batches", indexes = @Index(columnList = "productId, expiry"))
public class Batch {

	@Id
	private String code;

	private String productId;

	private LocalDate expiry;

	private int quantity;

	private int initialQuantity;

	/** Where it is in the 3PL warehouse, e.g. "R2-04". */
	private String location;

	protected Batch() {
	}

	public Batch(String code, String productId, LocalDate expiry, int quantity, String location) {
		this.code = code;
		this.productId = productId;
		this.expiry = expiry;
		this.quantity = quantity;
		this.initialQuantity = quantity;
		this.location = location;
	}

	public String getCode() {
		return code;
	}

	public String getProductId() {
		return productId;
	}

	public LocalDate getExpiry() {
		return expiry;
	}

	public int getQuantity() {
		return quantity;
	}

	public int getInitialQuantity() {
		return initialQuantity;
	}

	public String getLocation() {
		return location;
	}
}
