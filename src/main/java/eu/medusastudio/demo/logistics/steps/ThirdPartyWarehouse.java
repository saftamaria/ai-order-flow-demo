package eu.medusastudio.demo.logistics.steps;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.logistics.steps.BatchService.Pick;

/**
 * Step 6. The brand does not pack parcels itself: a 3PL (third-party logistics company) stores the stock and
 * ships it. The order goes to the 3PL's system as a pick list, with the batch of every jar on it. In real life
 * this is an HTTP call to the 3PL's API; here it is simulated.
 */
@Component
public class ThirdPartyWarehouse {

	public static final String NAME = "Demo Fulfilment (fictional 3PL, Netherlands)";

	public Map<String, Object> handOver(String shipmentId, List<Pick> picks) {
		int jars = picks.stream().mapToInt(Pick::quantity).sum();
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("warehouse", NAME);
		m.put("request", "POST /3pl/orders (simulated)");
		m.put("reference", shipmentId);
		m.put("pickList", picks.stream().map(p -> Map.<String, Object>of("batch", p.batch(), "expiry",
				p.expiry().toString(), "location", p.location(), "quantity", p.quantity())).toList());
		m.put("box", jars <= 2 ? "S" : "M");
		m.put("packingSlip", "batch numbers printed on it, so a recall can find every jar");
		return m;
	}
}
