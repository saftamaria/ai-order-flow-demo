package eu.medusastudio.demo.core.ai;

/** The agent's answer: what to do, why (one or two sentences), and where the answer came from. */
public record AiDecision(DecisionType decision, String reason, String suggestion, AiMode mode) {
}
