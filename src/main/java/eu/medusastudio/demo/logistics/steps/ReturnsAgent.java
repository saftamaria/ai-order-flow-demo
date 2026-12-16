package eu.medusastudio.demo.logistics.steps;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.ai.AiBudget;
import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.logistics.ai.Language;
import eu.medusastudio.demo.logistics.ai.ReturnCategory;
import eu.medusastudio.demo.logistics.ai.ReturnDecision;
import eu.medusastudio.demo.logistics.ai.ReturnFacts;
import eu.medusastudio.demo.logistics.ai.ReturnVerdict;
import eu.medusastudio.demo.logistics.ai.ReturnsAnswer;
import eu.medusastudio.demo.logistics.ai.ReturnsModel;
import eu.medusastudio.demo.logistics.ai.ReturnsModelUnavailableException;
import eu.medusastudio.demo.logistics.ai.ReturnsRules;
import eu.medusastudio.demo.logistics.ai.ReturnsRules.Reading;

/**
 * Step 10, the only step that uses a language model. In order:
 * <ol>
 * <li>the same words seen before? reuse that answer (CACHED, no cost);</li>
 * <li>AI switched off, or today's budget (shared by all demos) used up? fixed rules (SIMULATED);</li>
 * <li>otherwise ask the model (LIVE), then check its answer: the decision must be one the policy allows for the
 * category it chose, and the code's safety net still sends health, legal words and attempts to instruct the agent
 * to a person, whatever the model said.</li>
 * </ol>
 * Whatever happens, the return gets a decision: the model is never a single point of failure. And the sentence the
 * customer reads is always one of the approved templates (ReturnReply), never text from the model.
 */
@Component
public class ReturnsAgent {

	private static final int MAX_CACHED = 500;

	private final ReturnsModel model;
	private final AiBudget budget;
	private final DemoProperties props;
	private final Map<String, ReturnVerdict> cache = new ConcurrentHashMap<>();

	public ReturnsAgent(ReturnsModel model, AiBudget budget, DemoProperties props) {
		this.model = model;
		this.budget = budget;
		this.props = props;
	}

	public ReturnVerdict decide(ReturnFacts facts) {
		ReturnVerdict cached = cache.get(facts.cacheKey());
		if (cached != null) {
			return cached.withMode(AiMode.CACHED);
		}
		if (!props.aiEnabled()) {
			return ReturnsRules.decide(facts, "The AI model is switched off on this server, so the fixed returns rules decided.");
		}
		if (!budget.tryUse()) {
			return ReturnsRules.decide(facts, "Today's AI budget for the demos is used up, so the fixed returns rules decided.");
		}
		ReturnsAnswer answer;
		try {
			answer = model.read(facts);
		}
		catch (ReturnsModelUnavailableException e) {
			return ReturnsRules.decide(facts, "The AI model gave no answer (" + e.getMessage() + "), so the fixed returns rules decided.");
		}
		ReturnVerdict checked = check(answer, ReturnsRules.read(facts.message()));
		if (checked == null) {
			return ReturnsRules.decide(facts, "The AI answer broke the returns policy, so the code replaced it with the fixed rules.");
		}
		if (cache.size() >= MAX_CACHED) {
			cache.clear();
		}
		cache.put(facts.cacheKey(), checked);
		return checked;
	}

	/**
	 * The guard. Returns null when the answer cannot be used at all (missing fields, or a decision the policy does
	 * not allow for that category). Otherwise the model's answer, unless the safety net overrules it.
	 */
	static ReturnVerdict check(ReturnsAnswer a, Reading rules) {
		if (a == null || a.category() == null || a.decision() == null || !a.category().allowed().contains(a.decision())) {
			return null;
		}
		Language language = a.language() == null ? rules.language() : a.language();
		if (rules.safetyNet() && a.decision() != ReturnDecision.PERSON) {
			String why = rules.injection() ? "the message tries to give the agent instructions"
					: rules.category() == ReturnCategory.REACTION_OR_HEALTH ? "the message mentions a skin reaction or health"
							: "the message mentions legal action or a threat";
			return new ReturnVerdict(rules.category(), ReturnDecision.PERSON, language, AiMode.LIVE,
					"Safety net: " + why + ", so a person takes it, whatever the model said (it chose " + a.decision() + ").");
		}
		if (a.category() == ReturnCategory.CHANGED_MIND_UNOPENED && rules.mentionsOpened()) {
			return new ReturnVerdict(ReturnCategory.UNCLEAR, ReturnDecision.PERSON, language, AiMode.LIVE,
					"Safety net: the model read the product as unopened, but the message says it was opened or used, so a person checks.");
		}
		return new ReturnVerdict(a.category(), a.decision(), language, AiMode.LIVE, null);
	}

	public String modelName() {
		return model.name();
	}
}
