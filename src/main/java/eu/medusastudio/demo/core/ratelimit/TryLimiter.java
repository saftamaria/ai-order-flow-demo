package eu.medusastudio.demo.core.ratelimit;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import eu.medusastudio.demo.config.DemoProperties;

/**
 * "Two tries of each demo per visitor in 24 hours" (the shop, the logistics and the hotel demo count separately).
 *
 * The IP address is personal data (GDPR), so we keep only an HMAC fingerprint of it: the same address always
 * gives the same fingerprint, but without the secret key nobody can work back to the address. Fingerprints are
 * deleted once they are older than the window.
 */
@Service
public class TryLimiter {

	private static final Logger log = LoggerFactory.getLogger(TryLimiter.class);

	private final TryRecordRepository tries;
	private final DemoProperties props;
	private final Clock clock;
	private final SecretKeySpec key;

	public TryLimiter(TryRecordRepository tries, DemoProperties props, Clock clock) {
		this.tries = tries;
		this.props = props;
		this.clock = clock;
		byte[] secret;
		if (props.ipHashSecret() == null || props.ipHashSecret().isBlank()) {
			secret = new byte[32];
			new SecureRandom().nextBytes(secret);
			log.warn("demo.ip-hash-secret is empty: using a random key for this run");
		}
		else {
			secret = props.ipHashSecret().getBytes(StandardCharsets.UTF_8);
		}
		this.key = new SecretKeySpec(secret, "HmacSHA256");
	}

	public String fingerprint(String ip) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(key);
			return HexFormat.of().formatHex(mac.doFinal(ip.getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	public int remaining(String ipHash, DemoKind demo) {
		long used = tries.countByIpHashAndDemoAndUsedAtAfter(ipHash, demo, windowStart());
		return (int) Math.max(0, props.perIpLimit() - used);
	}

	/**
	 * Uses one try, or throws when none is left. Synchronized, so two clicks arriving at the same moment
	 * cannot both slip through.
	 */
	public synchronized int consume(String ipHash, DemoKind demo) {
		if (remaining(ipHash, demo) <= 0) {
			throw new LimitReachedException(props.perIpLimit(), props.window());
		}
		tries.save(new TryRecord(ipHash, demo, clock.instant()));
		return remaining(ipHash, demo);
	}

	public long usedInWindow() {
		return tries.countByUsedAtAfter(windowStart());
	}

	/** Every hour: forget fingerprints older than the window. */
	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1H")
	public void forgetOldTries() {
		int removed = tries.deleteOlderThan(windowStart());
		if (removed > 0) {
			log.info("Removed {} expired demo tries", removed);
		}
	}

	private Instant windowStart() {
		return clock.instant().minus(props.window());
	}
}
