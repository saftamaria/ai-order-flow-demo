package eu.medusastudio.demo.logistics.ai;

/**
 * The languages the returns desk recognises (ISO 639-1 codes). The reply to the customer is written from approved
 * templates in six of them; for the others it is in English.
 */
public enum Language {

	EN("English", true), DE("German", true), FR("French", true), IT("Italian", true), ES("Spanish", true),
	RO("Romanian", true), NL("Dutch", false), PL("Polish", false), OTHER("another language", false);

	private final String englishName;
	private final boolean hasTemplates;

	Language(String englishName, boolean hasTemplates) {
		this.englishName = englishName;
		this.hasTemplates = hasTemplates;
	}

	public String englishName() {
		return englishName;
	}

	public boolean hasTemplates() {
		return hasTemplates;
	}

	/** The language the reply is written in. */
	public Language replyLanguage() {
		return hasTemplates ? this : EN;
	}
}
