package eu.medusastudio.demo.logistics.steps;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.logistics.steps.CarrierSimulator.Label;

/**
 * Step 8. The carrier tells the store the parcel was delivered (in real life a webhook: the carrier calls the
 * store's API). The store then sends a care guide by e-mail. In the demo, time jumps to the delivery date and
 * nothing is sent.
 */
@Component
public class DeliverySimulator {

	public Map<String, Object> deliver(Label label, String productName) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("event", "POST /webhooks/carrier (simulated)");
		m.put("tracking", label.tracking());
		m.put("deliveredOn", label.estimatedDelivery().toString());
		m.put("proof", "photo at the door (simulated)");
		m.put("email", Map.of("subject", "Your " + productName + " has arrived: how to get the best from it",
				"sent", false));
		return m;
	}
}
