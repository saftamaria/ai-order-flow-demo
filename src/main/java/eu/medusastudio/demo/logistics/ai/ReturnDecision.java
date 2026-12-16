package eu.medusastudio.demo.logistics.ai;

/** What the returns agent may decide. */
public enum ReturnDecision {
	/** The money goes back; a free return label is sent. */
	REFUND,
	/** A new one ships now; the first one comes back with a free label. */
	EXCHANGE,
	/** Not accepted by the policy (opened skincare, for hygiene). */
	REFUSE,
	/** A human reads it and answers: nothing automatic happens. */
	PERSON
}
