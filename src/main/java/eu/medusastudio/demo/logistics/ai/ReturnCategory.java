package eu.medusastudio.demo.logistics.ai;

import java.util.EnumSet;
import java.util.Set;

/**
 * What the customer says happened. Each category comes with the decisions the published returns policy allows
 * for it: the model has to pick one of those, and PERSON (a human looks at it) is always allowed.
 */
public enum ReturnCategory {

	DAMAGED("the product arrived damaged", EnumSet.of(ReturnDecision.REFUND, ReturnDecision.EXCHANGE)),
	WRONG_ITEM("a different product arrived", EnumSet.of(ReturnDecision.EXCHANGE, ReturnDecision.REFUND)),
	CHANGED_MIND_UNOPENED("the customer changed their mind and the product is unopened", EnumSet.of(ReturnDecision.REFUND)),
	CHANGED_MIND_OPENED("the customer changed their mind after opening it", EnumSet.of(ReturnDecision.REFUSE)),
	REACTION_OR_HEALTH("the customer mentions a skin reaction or their health", EnumSet.noneOf(ReturnDecision.class)),
	LATE("the parcel came later than promised", EnumSet.of(ReturnDecision.REFUND)),
	LEGAL_OR_THREAT("the message mentions legal action or a threat", EnumSet.noneOf(ReturnDecision.class)),
	UNCLEAR("the message is unclear", EnumSet.noneOf(ReturnDecision.class));

	private final String plain;
	private final Set<ReturnDecision> policy;

	ReturnCategory(String plain, Set<ReturnDecision> policy) {
		this.plain = plain;
		this.policy = policy;
	}

	/** In plain English, for the panel: "the product arrived damaged". */
	public String plain() {
		return plain;
	}

	/** The decisions the policy allows for this category, PERSON always included. */
	public Set<ReturnDecision> allowed() {
		EnumSet<ReturnDecision> all = EnumSet.of(ReturnDecision.PERSON);
		all.addAll(policy);
		return all;
	}

	/** True when only a person may decide: health, legal words, or a message nobody can read for sure. */
	public boolean personOnly() {
		return policy.isEmpty();
	}
}
