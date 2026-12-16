package eu.medusastudio.demo.hotel.ai;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.hotel.catalog.HotelOption;

/**
 * The hotel's fixed rules for special requests. They do three jobs:
 * <ol>
 * <li>they say what the hotel may do for each kind of request ({@link #allowedActions}, {@link #extrasOnOffer}), so
 * a model can never, say, answer an allergy with a cake;</li>
 * <li>they read a request without any model (mode SIMULATED): keywords in six languages, then a language guess;</li>
 * <li>they write the sentence shown to the guest, from the four enums only ({@link #sentence}).</li>
 * </ol>
 */
public final class HotelRules {

	private HotelRules() {
	}

	// ---------- What the hotel may do ----------

	public static Set<GuestAction> allowedActions(RequestCategory category, Set<HotelOption> booked) {
		return switch (category) {
			case DIETARY_OR_ALLERGY, ACCESSIBILITY, COMPLAINT, OTHER -> EnumSet.of(GuestAction.FRONT_DESK);
			case LATE_ARRIVAL, EARLY_CHECK_IN, QUIET_ROOM, PARKING ->
				EnumSet.of(GuestAction.HANDLE_AUTOMATICALLY, GuestAction.FRONT_DESK);
			case CELEBRATION -> extrasOnOffer(category, booked).isEmpty()
					? EnumSet.of(GuestAction.HANDLE_AUTOMATICALLY, GuestAction.FRONT_DESK)
					: EnumSet.of(GuestAction.OFFER_EXTRA, GuestAction.HANDLE_AUTOMATICALLY, GuestAction.FRONT_DESK);
			case LATE_CHECK_OUT -> booked.contains(HotelOption.LATE_CHECKOUT)
					? EnumSet.of(GuestAction.HANDLE_AUTOMATICALLY, GuestAction.FRONT_DESK)
					: EnumSet.of(GuestAction.OFFER_EXTRA, GuestAction.FRONT_DESK);
		};
	}

	/** The extras that fit this kind of request, in order of preference, minus the ones already booked. */
	public static List<HotelExtra> extrasOnOffer(RequestCategory category, Set<HotelOption> booked) {
		List<HotelExtra> fit = switch (category) {
			case CELEBRATION -> List.of(HotelExtra.CELEBRATION_CAKE, HotelExtra.LATE_CHECKOUT, HotelExtra.SPA);
			case LATE_CHECK_OUT -> List.of(HotelExtra.LATE_CHECKOUT);
			default -> List.of();
		};
		return fit.stream().filter(e -> e.option().map(o -> !booked.contains(o)).orElse(true)).toList();
	}

	// ---------- Reading a request without a model ----------

	/** Fixed rules, no model: what step 7 does when the AI is off, the budget is used up or an answer was unusable. */
	public static GuestDecision decide(GuestRequestFacts facts, String note) {
		RequestCategory category = classify(facts.request());
		RequestLanguage language = detectLanguage(facts.request());
		List<HotelExtra> offers = extrasOnOffer(category, facts.booked());
		GuestAction action;
		HotelExtra extra = HotelExtra.NONE;
		if (RequestCategory.ALWAYS_A_PERSON.contains(category) || category == RequestCategory.OTHER) {
			action = GuestAction.FRONT_DESK;
		}
		else if ((category == RequestCategory.CELEBRATION || category == RequestCategory.LATE_CHECK_OUT) && !offers.isEmpty()) {
			action = GuestAction.OFFER_EXTRA;
			extra = offers.get(0);
		}
		else {
			action = GuestAction.HANDLE_AUTOMATICALLY;
		}
		return new GuestDecision(category, action, extra, language, sentence(category, action, extra), AiMode.SIMULATED, note);
	}

	/*
	 * Keywords, checked in this order: the safety categories first, so "a quiet room, my son has a nut allergy" is
	 * an allergy. Each entry is the start of a word (after accents are removed); "\\b" marks a whole word.
	 * English, German, French, Italian, Spanish and Romanian.
	 */
	private static final Map<RequestCategory, Pattern> KEYWORDS = new LinkedHashMap<>();

	static {
		words(RequestCategory.DIETARY_OR_ALLERGY, "allerg", "alerg", "anaphyla", "nuts?\\b", "peanut", "gluten", "coeliac",
				"celiac", "celiach", "lactos", "lattosio", "dairy free", "vegan", "vegetar", "halal", "kosher", "diabet",
				"intoleran", "epipen", "diet\\b", "dietary", "nuss", "nusse\\b", "erdnuss", "laktose", "noix\\b", "arachide",
				"cacahuete", "noci\\b", "nocciol", "nueces", "frutos secos", "nuci\\b", "arahide", "dieta\\b");
		words(RequestCategory.ACCESSIBILITY, "wheelchair", "wheel chair", "accessib", "accesib", "disabled", "disabilit",
				"mobility", "step free", "ground floor", "walking frame", "walker\\b", "crutches", "hearing impair", "deaf\\b",
				"blind\\b", "guide dog", "rollstuhl", "barrierefrei", "behindert", "gehbehind", "erdgeschoss", "rollator",
				"fauteuil roulant", "handicap", "mobilite reduite", "rez de chaussee", "pmr\\b", "sedia a rotelle",
				"carrozzina", "disabil", "piano terra", "deambulator", "silla de ruedas", "discapacid", "movilidad reducida",
				"planta baja", "scaun cu rotile", "scaun rulant", "dizabilit", "parter\\b", "carje\\b");
		words(RequestCategory.COMPLAINT, "complain", "disappoint", "unacceptable", "terrible", "awful", "refund", "angry",
				"furious", "dirty", "worst", "beschwer", "enttausch", "unzufrieden", "schmutzig", "inakzeptabel", "plainte",
				"decu\\b", "decue", "inacceptable", "rembours", "reclam", "lamentel", "delus", "inaccettabil", "sporc",
				"rimbors", "queja", "decepcion", "inaceptable", "sucio", "reembols", "plangere", "dezamagit", "inacceptabil",
				"murdar", "rambursa");
		words(RequestCategory.CELEBRATION, "anniversar", "birthday", "honeymoon", "celebrat", "engagement", "proposal\\b",
				"propose to", "wedding", "surprise", "jahrestag", "hochzeit", "geburtstag", "flitterwochen", "feiern",
				"uberrasch", "anniversaire", "lune de miel", "feter\\b", "celebr", "fiancailles", "anniversario", "compleanno",
				"luna di miele", "festeggi", "sorpres", "aniversar", "cumpleanos", "luna de miel", "zi de nastere",
				"ziua de nastere", "luna de miere", "sarbator", "surpriz", "nunta");
		words(RequestCategory.LATE_CHECK_OUT, "late check ?out", "check ?out late", "later check ?out", "leave later",
				"spat(?:er|es)? auschecken", "spate(?:r|re|ren)? (?:check ?out|abreise)", "depart tardif", "check ?out tardif",
				"sortie tardive", "check ?out posticipat", "uscita posticipata", "salida tardia", "check ?out tardio",
				"check ?out (?:mai )?tarziu", "plecare (?:mai )?tarzie");
		words(RequestCategory.EARLY_CHECK_IN, "early check ?in", "check ?in early", "arrive early", "arriving early",
				"early arrival", "in the morning", "fruh(?:er|e|en)? (?:an|ein|check)", "vormittag", "arrivee matinale",
				"arrivee anticipee", "enregistrement anticipe", "check ?in anticipe", "tot le matin", "check ?in anticipato",
				"arrivo anticipato", "arriviamo presto", "di mattina", "llegada temprana", "check ?in temprano",
				"entrada anticipada", "llegamos temprano", "temprano", "check ?in devreme", "sosire devreme", "ajungem devreme",
				"devreme");
		words(RequestCategory.LATE_ARRIVAL, "late arrival", "arriv(?:e|ing) late", "arrive (?:around|after|at|about) (?:1[0-2]|2[2-3])",
				"midnight", "1[01] ?pm\\b", "late at night", "lands? late", "late flight", "delayed", "spat(?:e|er)? an",
				"spate anreise", "spat abends", "spat\\b", "mitternacht", "gegen 2[23]", "um 2[23]", "arrivee tardive",
				"arriver tard", "arrivons tard", "tard le soir", "tard\\b", "minuit", "vers 2[23] ?h", "arrivo tardi",
				"arriviamo tardi", "tardi\\b", "tarda sera", "mezzanotte", "verso le 2[23]", "llegada tarde", "llegamos tarde",
				"llegaremos tarde", "medianoche", "a las 2[23]", "sosire tarzie", "ajungem tarziu", "tarziu",
				"pe la (?:ora )?2[23]", "miezul noptii", "late\\b");
		words(RequestCategory.QUIET_ROOM, "quiet", "noise", "noisy", "light sleeper", "away from the", "high floor",
				"top floor", "ruhig", "larm", "leise", "gerausch", "calme", "bruit", "silencieu", "tranquil", "silenzios",
				"rumor", "silencios", "ruido", "linistit", "liniste", "zgomot");
		words(RequestCategory.PARKING, "parking", "car park", "park (?:the|our|my) car", "garage", "ev charg",
				"charging point", "parkplatz", "parken", "tiefgarage", "stationnement", "garer\\b", "parcheggi",
				"aparcamiento", "aparcar", "estacionamiento", "garaje", "parcare", "garaj");
	}

	private static void words(RequestCategory category, String... starts) {
		KEYWORDS.put(category, Pattern.compile("(?<![\\p{L}\\p{N}])(?:" + String.join("|", starts) + ")"));
	}

	/** The kind of request, by keywords. Anything that matches nothing is OTHER: a person reads it. */
	public static RequestCategory classify(String request) {
		String text = normalise(request);
		for (Map.Entry<RequestCategory, Pattern> e : KEYWORDS.entrySet()) {
			if (e.getValue().matcher(text).find()) {
				return e.getKey();
			}
		}
		return RequestCategory.OTHER;
	}

	/** Lower case, no accents (ü → u, ș → s), and every run of punctuation turned into one space. */
	public static String normalise(String text) {
		if (text == null) {
			return "";
		}
		String s = text.toLowerCase(Locale.ROOT).replace("ß", "ss").replace("ł", "l").replace("ø", "o").replace("æ", "ae")
				.replace("œ", "oe");
		s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
		return s.replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
	}

	// ---------- Which language ----------

	private static final Map<RequestLanguage, Set<String>> COMMON_WORDS = new EnumMap<>(RequestLanguage.class);
	private static final Map<RequestLanguage, Pattern> LETTERS = new EnumMap<>(RequestLanguage.class);

	static {
		common(RequestLanguage.EN, "the and we our is are will would please with you my could have at from of to around there be us i");
		common(RequestLanguage.DE, "wir und der die das ist ein eine einen bitte mit unser unsere unseren fur um uhr nicht ich mein meine gibt es auf zu sind haben");
		common(RequestLanguage.FR, "nous et le la les est une pour avec merci notre nos vers mon ma mes aux du des je il de que pas sommes arrivons");
		common(RequestLanguage.IT, "siamo il per con una grazie nostro nostra alle che di della dell dall sono mio mia vorremmo potremmo avere lontano arriviamo abbiamo gli");
		common(RequestLanguage.ES, "nosotros y el los las es una para con gracias nuestro nuestra llegamos de que por mi mis hacer podemos antes habitacion somos tenemos del al");
		common(RequestLanguage.RO, "si noi este pentru cu va rog multumim ajungem nostru noastra meu mea avem nevoie de la o ne pe sunt foloseste tatal");
		common(RequestLanguage.NL, "wij en het een voor met onze ons graag kamer alstublieft bedankt komen laat zijn");
		common(RequestLanguage.PT, "nos os uma para com obrigado obrigada nosso nossa chegamos quarto por favor nao vamos");
		common(RequestLanguage.PL, "my w na z prosze dziekujemy nasz nasza pokoj przyjedziemy jest sie czy nie bardzo");
		common(RequestLanguage.NO, "vi og er til med vart rom takk kommer sent ikke har pa");
		LETTERS.put(RequestLanguage.RO, Pattern.compile("[ăâîșşțţ]"));
		LETTERS.put(RequestLanguage.DE, Pattern.compile("[äöüß]"));
		LETTERS.put(RequestLanguage.FR, Pattern.compile("[éèêàçœëû]"));
		LETTERS.put(RequestLanguage.ES, Pattern.compile("[ñ¿¡]"));
		LETTERS.put(RequestLanguage.PT, Pattern.compile("[ãõ]"));
		LETTERS.put(RequestLanguage.PL, Pattern.compile("[ąćęłńśźż]"));
		LETTERS.put(RequestLanguage.NO, Pattern.compile("[æøå]"));
	}

	private static void common(RequestLanguage language, String words) {
		COMMON_WORDS.put(language, Set.of(words.split(" ")));
	}

	/**
	 * A simple guess: count the very common words of each language ("wir", "und", "ist"...) and the letters only it
	 * uses (ș, ñ, ø...). The language with the most wins; no clue at all, or a text in another script, gives OTHER.
	 */
	public static RequestLanguage detectLanguage(String request) {
		if (request == null || request.isBlank()) {
			return RequestLanguage.OTHER;
		}
		String lower = request.toLowerCase(Locale.ROOT);
		long latin = lower.codePoints().filter(c -> Character.isLetter(c)
				&& Character.UnicodeScript.of(c) == Character.UnicodeScript.LATIN).count();
		long letters = lower.codePoints().filter(Character::isLetter).count();
		if (letters == 0 || latin * 2 < letters) {
			return RequestLanguage.OTHER;
		}
		Map<RequestLanguage, Integer> score = new EnumMap<>(RequestLanguage.class);
		List<String> tokens = new ArrayList<>(List.of(normalise(request).split(" ")));
		for (Map.Entry<RequestLanguage, Set<String>> e : COMMON_WORDS.entrySet()) {
			int n = (int) tokens.stream().filter(e.getValue()::contains).count();
			score.merge(e.getKey(), n, Integer::sum);
		}
		for (Map.Entry<RequestLanguage, Pattern> e : LETTERS.entrySet()) {
			int n = (int) e.getValue().matcher(lower).results().count();
			score.merge(e.getKey(), Math.min(n, 3) * 2, Integer::sum);
		}
		RequestLanguage best = RequestLanguage.OTHER;
		int bestScore = 0;
		for (RequestLanguage l : RequestLanguage.values()) {
			int s = score.getOrDefault(l, 0);
			if (s > bestScore) {
				best = l;
				bestScore = s;
			}
		}
		return best;
	}

	// ---------- The sentence the guest sees ----------

	/**
	 * The sentence shown on the page, written by the code from the enums alone. Whatever a request says, and
	 * whatever a model answers, the visitor only ever sees one of these fixed sentences.
	 */
	public static String sentence(RequestCategory c, GuestAction a, HotelExtra e) {
		return switch (a) {
			case FRONT_DESK -> switch (c) {
				case DIETARY_OR_ALLERGY -> "Over to the front desk: a person confirms the diet or allergy details with the "
						+ "kitchen before arrival. Health requests are never handled by the code alone.";
				case ACCESSIBILITY -> "Over to the front desk: a person checks that the room, the bathroom and the way to "
						+ "them suit the guest, and replies before arrival.";
				case COMPLAINT -> "Over to the duty manager: a person reads the message and replies to the guest personally.";
				case OTHER -> "Over to the front desk: the request does not fit a standard case, so a person reads it and replies.";
				default -> "Over to the front desk: a person confirms " + c.words() + " with the guest.";
			};
			case OFFER_EXTRA -> (c == RequestCategory.CELEBRATION ? "Noted: a celebration."
					: c == RequestCategory.LATE_CHECK_OUT ? "Noted: the guest would like to leave later."
							: "Noted: " + c.words() + ".")
					+ " The confirmation e-mail offers " + e.words() + ", to accept with one click.";
			case HANDLE_AUTOMATICALLY -> switch (c) {
				case LATE_ARRIVAL -> "Handled: the late arrival is noted on the booking. The room is held all night and "
						+ "the night porter has the key card ready.";
				case EARLY_CHECK_IN -> "Handled: housekeeping does this room first on arrival day. If it is ready early, "
						+ "the guest gets a message; luggage can wait at the desk.";
				case QUIET_ROOM -> "Handled: a room on the courtyard side, away from the lift and the street, is given to this booking.";
				case PARKING -> "Handled: a parking space is noted for the stay.";
				case CELEBRATION -> "Handled: the celebration is noted for the team. The fitting extras are already "
						+ "booked, so nothing more is offered.";
				case LATE_CHECK_OUT -> "Handled: the late check-out until 14:00 is already in the booking.";
				default -> "Handled: the request is noted on the booking.";
			};
		};
	}
}
