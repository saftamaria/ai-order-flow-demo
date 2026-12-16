package eu.medusastudio.demo.core.ratelimit;

import java.util.Arrays;
import java.util.Optional;

/**
 * The demos this app runs. Each has its own "2 tries per visitor per 24 hours", counted separately, and its own
 * API address for new runs (the LimitInterceptor checks the limit there before anything else happens).
 */
public enum DemoKind {

	SHOP("shop", "/api/orders"),
	LOGISTICS("logistics", "/api/shipments"),
	HOTEL("hotel", "/api/bookings");

	private final String key;
	private final String createPath;

	DemoKind(String key, String createPath) {
		this.key = key;
		this.createPath = createPath;
	}

	/** The short name used in URLs, e.g. /api/limits/me?demo=hotel. */
	public String key() {
		return key;
	}

	/** POST here starts a new run of this demo. */
	public String createPath() {
		return createPath;
	}

	public static Optional<DemoKind> fromKey(String key) {
		return Arrays.stream(values()).filter(d -> d.key.equalsIgnoreCase(key)).findFirst();
	}

	public static Optional<DemoKind> fromCreatePath(String path) {
		return Arrays.stream(values()).filter(d -> d.createPath.equals(path)).findFirst();
	}
}
