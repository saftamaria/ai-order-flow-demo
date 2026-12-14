package eu.medusastudio.demo.shop.steps;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.core.ai.DecisionType;
import eu.medusastudio.demo.shop.model.DemoOrder;
import eu.medusastudio.demo.shop.model.Product;

/** Step 10: the e-mail the customer would get. It is only shown on screen; nothing is sent. */
@Component
public class NotificationSimulator {

	public Map<String, Object> compose(DemoOrder order, Product product, DecisionType decision, String awb) {
		String body = switch (decision) {
			case MANUAL_REVIEW -> "Thank you for your order. Because of its size, a colleague will check it and contact you before anything is charged.";
			case BACKORDER -> "Thank you for your order. It ships as soon as the " + product.getName().toLowerCase() + " is back in stock.";
			case SPLIT_SHIPMENT -> "Thank you for your order. " + order.getReserved() + " ship today (tracking " + awb
					+ "), the rest as soon as they are back in stock.";
			default -> "Thank you for your order. It is on its way: tracking number " + awb + ".";
		};
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("to", order.getCustomerName() + " (no e-mail is sent in the demo)");
		data.put("subject", "Your demo order " + order.getId());
		data.put("body", body);
		return data;
	}
}
