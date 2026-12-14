package eu.medusastudio.demo.shop.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A product of the demo shop, with its (fictional) stock. JPA maps it to the table "stock". */
@Entity
@Table(name = "stock")
public class Product {

	@Id
	private String id;

	private String name;

	/** Price in euro cents: money is never a floating-point number. */
	private int priceCents;

	private int quantity;

	private int initialQuantity;

	/** Below this, the shop should reorder. */
	private int lowStockThreshold;

	private String shelf;

	protected Product() {
	}

	public Product(String id, String name, int priceCents, int quantity, int lowStockThreshold, String shelf) {
		this.id = id;
		this.name = name;
		this.priceCents = priceCents;
		this.quantity = quantity;
		this.initialQuantity = quantity;
		this.lowStockThreshold = lowStockThreshold;
		this.shelf = shelf;
	}

	public String getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public int getPriceCents() {
		return priceCents;
	}

	public int getQuantity() {
		return quantity;
	}

	public int getInitialQuantity() {
		return initialQuantity;
	}

	public int getLowStockThreshold() {
		return lowStockThreshold;
	}

	public String getShelf() {
		return shelf;
	}
}
