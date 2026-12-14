package eu.medusastudio.demo.shop.steps;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.ai.AiDecision;
import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.ai.DecisionType;
import eu.medusastudio.demo.shop.ai.AiBudget;
import eu.medusastudio.demo.shop.ai.DecisionModel;
import eu.medusastudio.demo.shop.ai.ModelAnswer;
import eu.medusastudio.demo.shop.ai.ModelUnavailableException;
import eu.medusastudio.demo.shop.ai.OrderFacts;
import eu.medusastudio.demo.shop.ai.ShopRules;

/**
 * Step 5, the only step that uses a language model. In order:
 * <ol>
 * <li>the code works out which decisions are possible for this stock situation (ShopRules.allowed);</li>
 * <li>the same situation seen before? reuse that answer (CACHED, no cost);</li>
 * <li>AI switched off, or today's budget used up? fixed rules (SIMULATED);</li>
 * <li>otherwise ask the model (LIVE) and check its answer against the shop rules before using it.</li>
 * </ol>
 * Whatever happens, the order gets a decision: the model is never a single point of failure.
 */
@Component
public class AiDecisionAgent {

	private static final int MAX_CACHED = 500;
	private static final int MAX_REASON = 280;

	private final DecisionModel model;
	private final AiBudget budget;
	private final DemoProperties props;
	private final Map<String, AiDecision> cache = new ConcurrentHashMap<>();

	public AiDecisionAgent(DecisionModel model, AiBudget budget, DemoProperties props) {
		this.model = model;
		this.budget = budget;
		this.props = props;
	}

	public AiDecision decide(OrderFacts facts) {
		AiDecision cached = cache.get(facts.cacheKey());
		if (cached != null) {
			return cached.withMode(AiMode.CACHED);
		}
		if (!props.aiEnabled()) {
			return ShopRules.decide(facts, "The AI model is switched off on this server, so the fixed shop rules decided.");
		}
		if (!budget.tryUse()) {
			return ShopRules.decide(facts, "Today's AI budget for the demo is used up, so the fixed shop rules decided.");
		}
		Set<DecisionType> allowed = ShopRules.allowed(facts);
		ModelAnswer answer;
		try {
			answer = model.decide(facts, allowed);
		}
		catch (ModelUnavailableException e) {
			return ShopRules.decide(facts, "The AI model gave no answer (" + e.getMessage() + "), so the fixed shop rules decided.");
		}
		AiDecision checked = check(answer, facts, allowed);
		if (checked == null) {
			return ShopRules.decide(facts, "The AI answer broke a shop rule, so the code replaced it with the fixed rules.");
		}
		if (cache.size() >= MAX_CACHED) {
			cache.clear();
		}
		cache.put(facts.cacheKey(), checked);
		return checked;
	}

	/** The guard: the model's answer is used only if it fits the rules. Returns null when it does not. */
	static AiDecision check(ModelAnswer a, OrderFacts f, Set<DecisionType> allowed) {
		if (a == null || a.decision() == null || !allowed.contains(a.decision())) {
			return null;
		}
		String reason = a.reason() == null ? "" : a.reason().strip();
		if (reason.isEmpty()) {
			return null;
		}
		if (reason.length() > MAX_REASON) {
			int cut = reason.lastIndexOf(' ', MAX_REASON - 1);
			reason = reason.substring(0, cut > 0 ? cut : MAX_REASON - 1) + "…";
		}
		String suggestion = a.decision() == DecisionType.SUGGEST_BUNDLE ? f.otherProductId() : null;
		return new AiDecision(a.decision(), reason, suggestion, AiMode.LIVE, null);
	}

	public String modelName() {
		return model.name();
	}

	public int callsToday() {
		return budget.usedToday();
	}
}
