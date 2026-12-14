package eu.medusastudio.demo.core.ratelimit;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** One used demo try. Only a fingerprint of the IP is stored, never the address itself. */
@Entity
@Table(name = "demo_tries", indexes = @Index(columnList = "ipHash, usedAt"))
public class TryRecord {

	@Id
	@GeneratedValue
	private Long id;

	private String ipHash;

	private Instant usedAt;

	protected TryRecord() {
	}

	public TryRecord(String ipHash, Instant usedAt) {
		this.ipHash = ipHash;
		this.usedAt = usedAt;
	}

	public Instant getUsedAt() {
		return usedAt;
	}
}
