package eu.medusastudio.demo.shop.steps;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Component;

/** Step 9. A real shop calls the courier's API for a label; here the AWB is made up and starts with DEMO. */
@Component
public class ShippingSimulator {

	public record Label(String awb, String carrier, LocalDate estimatedDelivery) {
	}

	private final Clock clock;

	public ShippingSimulator(Clock clock) {
		this.clock = clock;
	}

	public Label createLabel() {
		String awb = "DEMO-AWB-" + ThreadLocalRandom.current().nextInt(100000, 1000000);
		return new Label(awb, "Demo Courier", addWorkingDays(LocalDate.now(clock.withZone(ZoneOffset.UTC)), 2));
	}

	static LocalDate addWorkingDays(LocalDate from, int days) {
		LocalDate d = from;
		int added = 0;
		while (added < days) {
			d = d.plusDays(1);
			if (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) {
				added++;
			}
		}
		return d;
	}
}
