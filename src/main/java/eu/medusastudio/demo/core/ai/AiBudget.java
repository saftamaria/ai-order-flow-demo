package eu.medusastudio.demo.core.ai;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.config.DemoProperties;

/**
 * The daily cap on real model calls for the whole app, shared by every demo. Per-visitor limits do not protect the budget (a VPN gives
 * a new IP address); this does. Above the cap, the AI step of each demo uses its fixed rules and says so.
 */
@Component
public class AiBudget {

	private final int cap;
	private final Clock clock;
	private LocalDate day;
	private int used;

	public AiBudget(DemoProperties props, Clock clock) {
		this.cap = props.aiDailyCap();
		this.clock = clock;
	}

	/** Takes one call from today's budget, or returns false when it is used up. */
	public synchronized boolean tryUse() {
		rollOver();
		if (used >= cap) {
			return false;
		}
		used++;
		return true;
	}

	public synchronized int usedToday() {
		rollOver();
		return used;
	}

	public int cap() {
		return cap;
	}

	private void rollOver() {
		LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
		if (!today.equals(day)) {
			day = today;
			used = 0;
		}
	}
}
