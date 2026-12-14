package eu.medusastudio.demo.core.ratelimit;

import java.time.Duration;

/** Thrown when a visitor has used every demo try; ApiExceptionHandler turns it into HTTP 429. */
public class LimitReachedException extends RuntimeException {

	private final int max;
	private final Duration window;

	public LimitReachedException(int max, Duration window) {
		super("Demo try limit reached");
		this.max = max;
		this.window = window;
	}

	public int getMax() {
		return max;
	}

	public Duration getWindow() {
		return window;
	}
}
