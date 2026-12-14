package eu.medusastudio.demo.shop.ai;

import java.util.EnumSet;
import java.util.Set;

import eu.medusastudio.demo.core.ai.AiDecision;
import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.ai.DecisionType;

/**
 * The shop's fixed rules. They do two jobs: they decide when no model is used (mode SIMULATED), and they say which
 * decisions are possible at all, so a model can never approve an order the shelf cannot fill.
 */
public final class ShopRules {

	public static final int REVIEW_FROM = 8;

	private ShopRules() {
	}

	/** The decisions that make sense for this stock situation. The model must pick one of these. */
	public static Set<DecisionType> allowed(OrderFacts f) {
		if (f.inStock() == 0) {
			return EnumSet.of(DecisionType.BACKORDER, DecisionType.MANUAL_REVIEW);
		}
		if (f.quantity() > f.inStock()) {
			return EnumSet.of(DecisionType.SPLIT_SHIPMENT, DecisionType.BACKORDER, DecisionType.MANUAL_REVIEW);
		}
		return EnumSet.of(DecisionType.APPROVE, DecisionType.SUGGEST_BUNDLE, DecisionType.MANUAL_REVIEW);
	}

	public static AiDecision decide(OrderFacts f, String note) {
		int qty = f.quantity();
		if (qty >= REVIEW_FROM) {
			return new AiDecision(DecisionType.MANUAL_REVIEW,
					qty + " units in one order looks like a business purchase. A person checks it before any payment is taken.",
					null, AiMode.SIMULATED, note);
		}
		if (f.inStock() == 0) {
			return new AiDecision(DecisionType.BACKORDER,
					"There is none on the shelf right now. The order is accepted and ships after the next restock.",
					null, AiMode.SIMULATED, note);
		}
		if (qty > f.inStock()) {
			return new AiDecision(DecisionType.SPLIT_SHIPMENT,
					"You asked for " + qty + " and " + f.inStock() + " are on the shelf. Those ship now, the other "
							+ (qty - f.inStock()) + " after the restock, so you are not kept waiting for all of them.",
					null, AiMode.SIMULATED, note);
		}
		if ("uv-lamp".equals(f.productId())) {
			return new AiDecision(DecisionType.SUGGEST_BUNDLE,
					"Everything is in stock. A lamp works best with a repellent for when you are outdoors, so a spray is suggested with it.",
					f.otherProductId(), AiMode.SIMULATED, note);
		}
		return new AiDecision(DecisionType.APPROVE, "Everything is in stock and the order is ordinary: approved.", null,
				AiMode.SIMULATED, note);
	}
}
