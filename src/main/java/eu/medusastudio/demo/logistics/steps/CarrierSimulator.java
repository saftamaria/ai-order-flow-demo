package eu.medusastudio.demo.logistics.steps;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.logistics.Destination;

/**
 * Step 7. A real 3PL books the carrier through the carrier's API and gets a tracking number back; here it is made
 * up and starts with DEMO. Inside the EU a parcel crosses borders with no paperwork (the single market). The UK
 * is outside the EU since 2021, so a parcel going there needs a customs declaration.
 */
@Component
public class CarrierSimulator {

	public record Label(String tracking, String carrier, LocalDate estimatedDelivery, Map<String, Object> customs) {
	}

	private final Clock clock;

	public CarrierSimulator(Clock clock) {
		this.clock = clock;
	}

	public Label ship(Destination d, String totalForCustoms) {
		String tracking = "DEMO-TRK-" + ThreadLocalRandom.current().nextInt(100000, 1000000);
		LocalDate eta = addWorkingDays(LocalDate.now(clock.withZone(ZoneOffset.UTC)), d.deliveryDays());
		Map<String, Object> customs = null;
		if (!d.inEu()) {
			customs = new LinkedHashMap<>();
			customs.put("declaration", "required: the UK is outside the EU");
			customs.put("hsCode", "3304.99 (skin-care preparations)");
			customs.put("declaredValue", totalForCustoms);
			customs.put("origin", "EU: no duty under the EU-UK trade agreement, with a statement of origin");
			customs.put("incoterm", "DDP: the seller pays any charges, the customer pays nothing at the door");
		}
		return new Label(tracking, d.inEu() ? "Demo Parcel Europe" : "Demo Parcel Europe + UK partner", eta, customs);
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
