package eu.medusastudio.demo.logistics.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.logistics.Destination;
import eu.medusastudio.demo.logistics.ai.ReturnCategory;
import eu.medusastudio.demo.logistics.ai.ReturnDecision;

/** One demo order shipped abroad, from the store to the return. Deleted after 24 hours, like everything else. */
@Entity
@Table(name = "shipments", indexes = { @Index(columnList = "createdAt"), @Index(columnList = "destination") })
public class Shipment {

	@Id
	private String id;

	private String productId;

	private int quantity;

	@Enumerated(EnumType.STRING)
	private Destination destination;

	private String postcode;

	private String customerName;

	/** What the customer writes after delivery (any language, at most 280 characters). */
	@Column(length = 300)
	private String returnMessage;

	@Enumerated(EnumType.STRING)
	private ShipmentStatus status;

	/** The batches the jars came from, "code:quantity" separated by commas, e.g. "BC-L2:4,BC-L3:1". */
	private String picks;

	private String currency;

	private long netMinor;

	private long vatMinor;

	private long totalMinor;

	private String tracking;

	@Enumerated(EnumType.STRING)
	private ReturnCategory returnCategory;

	@Enumerated(EnumType.STRING)
	private ReturnDecision decision;

	@Enumerated(EnumType.STRING)
	private AiMode aiMode;

	private long refundedMinor;

	private Instant createdAt;

	private Instant finishedAt;

	protected Shipment() {
	}

	public Shipment(String id, String productId, int quantity, Destination destination, String postcode,
			String customerName, String returnMessage, Instant createdAt) {
		this.id = id;
		this.productId = productId;
		this.quantity = quantity;
		this.destination = destination;
		this.postcode = postcode;
		this.customerName = customerName;
		this.returnMessage = returnMessage;
		this.createdAt = createdAt;
		this.status = ShipmentStatus.RECEIVED;
		this.currency = destination.currency();
	}

	public void invoiced(long net, long vat, long total) {
		this.netMinor = net;
		this.vatMinor = vat;
		this.totalMinor = total;
		this.status = ShipmentStatus.INVOICED;
	}

	public void decided(ReturnCategory category, ReturnDecision decision, AiMode mode) {
		this.returnCategory = category;
		this.decision = decision;
		this.aiMode = mode;
		this.status = ShipmentStatus.RETURN_DECIDED;
	}

	public String getId() {
		return id;
	}

	public String getProductId() {
		return productId;
	}

	public int getQuantity() {
		return quantity;
	}

	public Destination getDestination() {
		return destination;
	}

	public String getPostcode() {
		return postcode;
	}

	public String getCustomerName() {
		return customerName;
	}

	public String getReturnMessage() {
		return returnMessage;
	}

	public ShipmentStatus getStatus() {
		return status;
	}

	public void setStatus(ShipmentStatus status) {
		this.status = status;
	}

	public String getPicks() {
		return picks;
	}

	public void setPicks(String picks) {
		this.picks = picks;
	}

	public String getCurrency() {
		return currency;
	}

	public long getNetMinor() {
		return netMinor;
	}

	public long getVatMinor() {
		return vatMinor;
	}

	public long getTotalMinor() {
		return totalMinor;
	}

	public String getTracking() {
		return tracking;
	}

	public void setTracking(String tracking) {
		this.tracking = tracking;
	}

	public ReturnCategory getReturnCategory() {
		return returnCategory;
	}

	public ReturnDecision getDecision() {
		return decision;
	}

	public AiMode getAiMode() {
		return aiMode;
	}

	public long getRefundedMinor() {
		return refundedMinor;
	}

	public void setRefundedMinor(long refundedMinor) {
		this.refundedMinor = refundedMinor;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getFinishedAt() {
		return finishedAt;
	}

	public void setFinishedAt(Instant finishedAt) {
		this.finishedAt = finishedAt;
	}
}
