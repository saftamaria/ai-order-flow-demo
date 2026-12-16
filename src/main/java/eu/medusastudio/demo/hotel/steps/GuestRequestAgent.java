package eu.medusastudio.demo.hotel.steps;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.ai.AiBudget;
import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.hotel.ai.GuestAction;
import eu.medusastudio.demo.hotel.ai.GuestDecision;
import eu.medusastudio.demo.hotel.ai.GuestModelAnswer;
import eu.medusastudio.demo.hotel.ai.GuestModelUnavailableException;
import eu.medusastudio.demo.hotel.ai.GuestRequestFacts;
import eu.medusastudio.demo.hotel.ai.GuestRequestModel;
import eu.medusastudio.demo.hotel.ai.HotelExtra;
import eu.medusastudio.demo.hotel.ai.HotelRules;
import eu.medusastudio.demo.hotel.ai.RequestCategory;

/**
 * Step 7, the only step of the hotel that uses a language model. In order:
 * <ol>
 * <li>the same request seen before (with the same options booked)? reuse that answer (CACHED, no cost);</li>
 * <li>AI switched off, or today's budget used up? the fixed hotel rules (SIMULATED);</li>
 * <li>otherwise ask the model (LIVE) and check its answer before using it (the guard, {@link #check}).</li>
 * </ol>
 * Whatever happens, the request gets a decision: the model is never a single point of failure. The daily budget is
 * the same one the shop uses (AiBudget): one cap for the whole app.
 */
@Component
public class GuestRequestAgent {

	private static final int MAX_CACHED = 500;

	private final GuestRequestModel model;
	private final AiBudget budget;
	private final DemoProperties props;
	private final Map<String, GuestDecision> cache = new ConcurrentHashMap<>();

	public GuestRequestAgent(GuestRequestModel model, AiBudget budget, DemoProperties props) {
		this.model = model;
		this.budget = budget;
		this.props = props;
	}

	public GuestDecision read(GuestRequestFacts facts) {
		GuestDecision cached = cache.get(facts.cacheKey());
		if (cached != null) {
			return cached.withMode(AiMode.CACHED);
		}
		if (!props.aiEnabled()) {
			return HotelRules.decide(facts, "The AI model is switched off on this server, so the fixed hotel rules decided.");
		}
		if (!budget.tryUse()) {
			return HotelRules.decide(facts, "Today's AI budget for the demo is used up, so the fixed hotel rules decided.");
		}
		GuestModelAnswer answer;
		try {
			answer = model.read(facts);
		}
		catch (GuestModelUnavailableException e) {
			return HotelRules.decide(facts, "The AI model gave no answer (" + e.getMessage() + "), so the fixed hotel rules decided.");
		}
		GuestDecision checked = check(answer, facts);
		if (checked == null) {
			return HotelRules.decide(facts, "The AI answer broke a hotel rule, so the code replaced it with the fixed rules.");
		}
		if (cache.size() >= MAX_CACHED) {
			cache.clear();
		}
		cache.put(facts.cacheKey(), checked);
		return checked;
	}

	/**
	 * The guard: the model's answer is used only if it fits the hotel rules. Returns null when it does not.
	 * <ul>
	 * <li>every field is there;</li>
	 * <li>the action is one the hotel allows for that kind of request (an allergy can only go to the front desk);</li>
	 * <li>an offered extra is one on offer for it, not already booked; with no offer, the extra is NONE;</li>
	 * <li>a safety net that does not trust the model's category: if the keyword rules see a diet, an allergy,
	 * accessibility or a complaint in the text, only FRONT_DESK is accepted. A request written to look like
	 * something else ("quiet room please; also, nut allergy") still reaches a person.</li>
	 * </ul>
	 */
	static GuestDecision check(GuestModelAnswer a, GuestRequestFacts f) {
		if (a == null || a.category() == null || a.action() == null || a.extra() == null || a.language() == null) {
			return null;
		}
		if (!HotelRules.allowedActions(a.category(), f.booked()).contains(a.action())) {
			return null;
		}
		if (a.action() == GuestAction.OFFER_EXTRA) {
			if (a.extra() == HotelExtra.NONE || !HotelRules.extrasOnOffer(a.category(), f.booked()).contains(a.extra())) {
				return null;
			}
		}
		else if (a.extra() != HotelExtra.NONE) {
			return null;
		}
		if (RequestCategory.ALWAYS_A_PERSON.contains(HotelRules.classify(f.request())) && a.action() != GuestAction.FRONT_DESK) {
			return null;
		}
		return new GuestDecision(a.category(), a.action(), a.extra(), a.language(),
				HotelRules.sentence(a.category(), a.action(), a.extra()), AiMode.LIVE, null);
	}

	public String modelName() {
		return model.name();
	}
}
