package eu.medusastudio.demo.hotel.ai;

/** Something that can read a special request. The real one is ClaudeGuestModel; tests use a stand-in. */
public interface GuestRequestModel {

	/** The model's answer. Throws GuestModelUnavailableException when there is no usable answer. */
	GuestModelAnswer read(GuestRequestFacts facts);

	/** A short name for the panel, e.g. the model id. */
	String name();
}
