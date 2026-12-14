package eu.medusastudio.demo.shop.ai;

import java.util.Set;

import eu.medusastudio.demo.core.ai.DecisionType;

/** Something that can decide an order. The real one is ClaudeDecisionModel; tests use a stand-in. */
public interface DecisionModel {

	/** The model's answer. Throws ModelUnavailableException when there is no usable answer. */
	ModelAnswer decide(OrderFacts facts, Set<DecisionType> allowed);

	/** A short name for the panel, e.g. the model id. */
	String name();
}
