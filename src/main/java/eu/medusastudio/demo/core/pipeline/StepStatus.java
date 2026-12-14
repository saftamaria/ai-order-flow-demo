package eu.medusastudio.demo.core.pipeline;

/** RUNNING while a step works; then DONE, WARNING (done, but look at this) or SKIPPED. */
public enum StepStatus {
	RUNNING, DONE, WARNING, SKIPPED
}
