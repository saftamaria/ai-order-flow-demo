package eu.medusastudio.demo.core.ratelimit;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** One used demo try. Only a fingerprint of the IP is stored, never the address itself. */
@Entity
@Table(name = "demo_tries", indexes = @Index(columnList = "ipHash, demo, usedAt"))
public class TryRecord {

	@Id
	@GeneratedValue
	private Long id;

	private String ipHash;

	/** Which demo the try was used on: each demo counts its own tries. */
	@Enumerated(EnumType.STRING)
	private DemoKind demo;

	private Instant usedAt;

	protected TryRecord() {
	}

	public TryRecord(String ipHash, DemoKind demo, Instant usedAt) {
		this.ipHash = ipHash;
		this.demo = demo;
		this.usedAt = usedAt;
	}

	public Instant getUsedAt() {
		return usedAt;
	}
}
