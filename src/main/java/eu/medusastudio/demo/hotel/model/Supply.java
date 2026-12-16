package eu.medusastudio.demo.hotel.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Something housekeeping or the kitchen uses up, with what is in the store room. Table "hotel_supplies". */
@Entity
@Table(name = "hotel_supplies")
public class Supply {

	@Id
	private String id;

	private String name;

	private int quantity;

	private int initialQuantity;

	/** Below this, the laundry or the supplier is asked for more. */
	private int lowStockThreshold;

	/** Who refills it: "laundry", "supplier" or "kitchen". */
	private String refilledBy;

	protected Supply() {
	}

	public Supply(String id, String name, int quantity, int lowStockThreshold, String refilledBy) {
		this.id = id;
		this.name = name;
		this.quantity = quantity;
		this.initialQuantity = quantity;
		this.lowStockThreshold = lowStockThreshold;
		this.refilledBy = refilledBy;
	}

	public String getId() {
		return id;
	}

	public String getName() {
		return name;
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

	public String getRefilledBy() {
		return refilledBy;
	}
}
