package eu.medusastudio.demo.shop.model;

import java.time.Instant;

import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.ai.DecisionType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One demo order, a row in the table "orders". Deleted after the retention window. */
@Entity
@Table(name = "orders")
public class DemoOrder {

	@Id
	private String id;

	private String productId;

	private int quantity;

	private String customerName;

	@Enumerated(EnumType.STRING)
	private OrderStatus status;

	@Enumerated(EnumType.STRING)
	private DecisionType decision;

	@Enumerated(EnumType.STRING)
	private AiMode aiMode;

	private int reserved;

	private String awb;

	private Instant createdAt;

	private Instant finishedAt;

	protected DemoOrder() {
	}

	public DemoOrder(String id, String productId, int quantity, String customerName, Instant createdAt) {
		this.id = id;
		this.productId = productId;
		this.quantity = quantity;
		this.customerName = customerName;
		this.status = OrderStatus.RECEIVED;
		this.createdAt = createdAt;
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

	public String getCustomerName() {
		return customerName;
	}

	public OrderStatus getStatus() {
		return status;
	}

	public void setStatus(OrderStatus status) {
		this.status = status;
	}

	public DecisionType getDecision() {
		return decision;
	}

	public AiMode getAiMode() {
		return aiMode;
	}

	public void decide(DecisionType decision, AiMode aiMode) {
		this.decision = decision;
		this.aiMode = aiMode;
	}

	public int getReserved() {
		return reserved;
	}

	public void setReserved(int reserved) {
		this.reserved = reserved;
	}

	public String getAwb() {
		return awb;
	}

	public void setAwb(String awb) {
		this.awb = awb;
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
