package eu.medusastudio.demo.logistics.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A product of the fictional skincare brand. The stock itself is in batches (see Batch). */
@Entity
@Table(name = "care_products")
public class CareProduct {

	@Id
	private String id;

	private String name;

	/** "50 ml jar", "30 ml bottle"... */
	private String size;

	/** Price before VAT in euro cents. The invoice converts it and adds the destination's VAT. */
	private long priceEuroCents;

	protected CareProduct() {
	}

	public CareProduct(String id, String name, String size, long priceEuroCents) {
		this.id = id;
		this.name = name;
		this.size = size;
		this.priceEuroCents = priceEuroCents;
	}

	public String getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getSize() {
		return size;
	}

	public long getPriceEuroCents() {
		return priceEuroCents;
	}

	/** What one item is called, from the size: "50 ml jar" -> "jar". */
	public String unit() {
		return size.substring(size.lastIndexOf(' ') + 1);
	}
}
