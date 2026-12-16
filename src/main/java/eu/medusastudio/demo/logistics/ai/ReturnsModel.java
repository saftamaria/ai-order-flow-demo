package eu.medusastudio.demo.logistics.ai;

/** Something that can read a return request. The real one is ClaudeReturnsModel; tests use a stand-in. */
public interface ReturnsModel {

	/** The model's answer. Throws ReturnsModelUnavailableException when there is no usable answer. */
	ReturnsAnswer read(ReturnFacts facts);

	/** A short name for the panel, e.g. the model id. */
	String name();
}
