package eu.medusastudio.demo.core.ai;

/**
 * Where a decision came from, shown honestly in the panel.
 * LIVE: a language model answered now. CACHED: a model answer reused for a similar order.
 * SIMULATED: fixed rules, no model (this version, or when the daily AI budget is used up).
 */
public enum AiMode {
	LIVE, CACHED, SIMULATED
}
