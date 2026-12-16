package eu.medusastudio.demo.hotel.ai;

/** The language a request is written in: the ISO 639-1 code, from a fixed list (OTHER for anything else). */
public enum RequestLanguage {

	EN("English", "Thank you"),
	DE("German", "Vielen Dank"),
	FR("French", "Merci"),
	IT("Italian", "Grazie"),
	ES("Spanish", "Gracias"),
	RO("Romanian", "Mulțumim"),
	NL("Dutch", "Dank u wel"),
	PT("Portuguese", "Obrigado"),
	PL("Polish", "Dziękujemy"),
	NO("Norwegian", "Tusen takk"),
	OTHER("another language", "Thank you");

	private final String english;
	private final String thanks;

	RequestLanguage(String english, String thanks) {
		this.english = english;
		this.thanks = thanks;
	}

	/** The ISO 639-1 code, e.g. "de"; "und" (undetermined) for OTHER. */
	public String code() {
		return this == OTHER ? "und" : name().toLowerCase();
	}

	public String english() {
		return english;
	}

	/** A fixed "thank you" in this language, for the first line of the confirmation e-mail. */
	public String thanks() {
		return thanks;
	}
}
