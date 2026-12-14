package eu.medusastudio.demo.shop.steps;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.shop.Money;
import eu.medusastudio.demo.shop.model.DemoOrder;
import eu.medusastudio.demo.shop.model.Product;

/** Step 6. A real shop would ask a payment provider to authorise the card; here nothing is charged, ever. */
@Component
public class PaymentSimulator {

	public Map<String, Object> authorise(DemoOrder order, Product product) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("orderTotal", Money.euro((long) product.getPriceCents() * order.getQuantity()));
		data.put("charged", Money.euro(0));
		data.put("paidBy", "the founder (it is on the house)");
		data.put("authorisation", "DEMO-AUTH-" + order.getId().replace("DEMO-", ""));
		return data;
	}
}
