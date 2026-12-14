package eu.medusastudio.demo.shop.steps;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.core.ai.AiDecision;
import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.ai.DecisionType;
import eu.medusastudio.demo.shop.model.DemoOrder;
import eu.medusastudio.demo.shop.model.Product;
import eu.medusastudio.demo.shop.steps.StockService.StockCheck;

/**
 * Step 5, the only step meant for a language model.
 *
 * This version decides with fixed rules (mode SIMULATED), so the demo costs nothing to run. The next version
 * sends the same facts (order, stock, shop rules) to a small model, asks for strict JSON with the same fields,
 * caches answers for similar orders and falls back to these rules when the daily AI budget is used up.
 */
@Component
public class AiDecisionAgent {

	static final int REVIEW_FROM = 8;
	static final String BUNDLE_FOR = "uv-lamp";
	static final String BUNDLE_WITH = "mosquito-spray";

	public AiDecision decide(DemoOrder order, Product product, StockCheck stock) {
		int qty = order.getQuantity();
		if (qty >= REVIEW_FROM) {
			return new AiDecision(DecisionType.MANUAL_REVIEW,
					qty + " units in one order looks like a business purchase. A person checks it before any payment is taken.",
					null, AiMode.SIMULATED);
		}
		if (stock.inStock() == 0) {
			return new AiDecision(DecisionType.BACKORDER,
					"There is none on the shelf right now. The order is accepted and ships after the next restock.",
					null, AiMode.SIMULATED);
		}
		if (!stock.enough()) {
			return new AiDecision(DecisionType.SPLIT_SHIPMENT,
					"You asked for " + qty + " and " + stock.inStock() + " are on the shelf. Those ship now, the other "
							+ (qty - stock.inStock()) + " after the restock, so you are not kept waiting for all of them.",
					null, AiMode.SIMULATED);
		}
		if (BUNDLE_FOR.equals(product.getId())) {
			return new AiDecision(DecisionType.SUGGEST_BUNDLE,
					"Everything is in stock. A lamp works best with a repellent for when you are outdoors, so a spray is suggested with it.",
					BUNDLE_WITH, AiMode.SIMULATED);
		}
		return new AiDecision(DecisionType.APPROVE, "Everything is in stock and the order is ordinary: approved.", null,
				AiMode.SIMULATED);
	}
}
