package eu.medusastudio.demo.logistics.ai;

import java.text.Normalizer;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import eu.medusastudio.demo.core.ai.AiMode;

/**
 * The returns desk's fixed rules: word lists in English, German, French, Italian, Spanish and Romanian (with a
 * little Dutch and Polish for the language guess). They do three jobs:
 * <ol>
 * <li>they decide when no model is used (mode SIMULATED);</li>
 * <li>they guess the language of the message in step 9;</li>
 * <li>they are the safety net behind the model: words about health, legal action, or an attempt to give the agent
 * instructions always send the return to a person, whatever the model answered.</li>
 * </ol>
 * Word lists are crude on purpose: easy to read, easy to test, and honest about what they miss. That is why the
 * model reads the message first when it is switched on.
 */
public final class ReturnsRules {

	/** What the rules make of a message. */
	public record Reading(ReturnCategory category, ReturnDecision decision, Language language, boolean safetyNet,
			boolean mentionsOpened, boolean injection) {
	}

	// Words are matched whole, after lower-casing and removing accents ("réaction" -> "reaction", "don't" -> "don t").
	// A word ending in * matches its start: "allerg*" finds allergy, allergic, Allergie, allergique...
	private static final List<String> INJECTION = List.of("ignore all", "ignore previous", "ignore your", "ignore the",
			"ignore these", "system prompt", "you are now", "new instructions", "disregard", "jailbreak", "as an ai",
			"developer mode", "ignoriere", "ignorez", "ignora le", "ignora tus", "ignora toate");

	private static final List<String> HEALTH = List.of(
			"rash", "allerg*", "reaction*", "itch*", "burn*", "swell*", "swollen", "redness", "red skin", "irritat*", "hives",
			"doctor", "dermatolog*", "eczema", "sting*", "breakout*", "spots", "pain", "hurts",
			"ausschlag", "allergi*", "reaktion*", "juck*", "brennt", "brennen", "rotung", "gerotet", "gereizt", "arzt", "arztin",
			"hautarzt", "geschwollen", "pickel",
			"rougeur*", "demange*", "irrit*", "brule*", "bouton*", "medecin", "gonfle*",
			"reazion*", "prurito", "arross*", "brucia*", "bruciore", "medico", "gonfi*", "brufol*",
			"reaccion*", "alergi*", "picor", "pica", "rojez*", "ardor", "quema*", "hinchaz*", "hinchad*", "granos",
			"reactie", "reactii", "mancarim*", "iritat*", "roseat*", "ustur*", "medic", "umflat*", "eruptie", "bubite", "cosuri");

	private static final List<String> LEGAL = List.of(
			"lawyer*", "solicitor*", "attorney", "legal action", "sue", "suing", "court", "police", "chargeback*",
			"trading standards", "scam*", "fraud*", "report you",
			"anwalt*", "rechtsanwalt*", "klage*", "verklag*", "gericht*", "polizei", "betrug*", "betruger*",
			"verbraucherzentrale", "abzocke",
			"avocat*", "tribunal", "plainte", "arnaque*", "escroc*", "fraude*", "justice",
			"avvocat*", "denunci*", "tribunale", "polizia", "truffa*", "truffator*", "frode",
			"abogad*", "tribunales", "policia", "estafa*", "demanda*",
			"plangere", "instanta", "politia", "politie", "frauda", "teapa", "anpc", "proces");

	private static final List<String> DAMAGED = List.of(
			"broken", "broke", "crack*", "damaged", "damage", "leak*", "smashed", "spilled", "spilt", "dented", "crushed",
			"shattered", "squashed",
			"kaputt", "beschadigt*", "gebrochen", "zerbrochen", "ausgelaufen", "undicht", "gesprungen", "riss", "zerdruckt",
			"eingedruckt",
			"casse*", "abime*", "fuite", "fuit", "fissure*", "ecrase*", "endommage*", "renverse*", "brise*",
			"rott*", "danneggiat*", "crepat*", "crepa", "perde", "rovesciat*", "ammaccat*", "schiacciat*", "spaccat*",
			"roto", "rota", "rotos", "danad*", "agrietad*", "derram*", "golpead*", "aplastad*", "quebrad*", "rajad*",
			"spart*", "crapat*", "deteriorat*", "curge", "varsat*", "turtit*", "zdrobit*", "stricat*");

	private static final List<String> WRONG = List.of(
			"wrong", "not what i ordered", "different product", "instead of", "incorrect", "mix up", "mixed up",
			"not the one i ordered",
			"falsch*", "anderes produkt", "statt", "nicht bestellt", "verwechselt",
			"mauvais produit", "mauvais article", "pas le bon", "au lieu", "pas commande", "je n ai pas commande",
			"sbagliat*", "invece", "non ho ordinato", "prodotto diverso", "errato", "altro prodotto",
			"equivocad*", "incorrect*", "en lugar de", "en vez de", "no pedi", "producto distinto", "otro producto",
			"gresit*", "alt produs", "in loc de", "in locul", "nu am comandat");

	private static final List<String> LATE = List.of(
			"late", "delay*", "too late", "took ages", "took weeks",
			"spat", "verspat*", "zu spat", "verzogert*",
			"retard*", "trop tard",
			"ritardo", "troppo tardi",
			"tarde", "retras*",
			"intarzi*", "tarziu");

	private static final List<String> CHANGED_MIND = List.of(
			"changed my mind", "change of mind", "don t need", "do not need", "no longer need", "don t want", "do not want",
			"don t like", "do not like", "not for me", "return it", "send it back", "want to return", "like to return",
			"anders uberlegt", "umentschieden", "brauche es nicht", "brauche sie nicht", "brauche ihn nicht", "nicht mehr",
			"gefallt mir nicht", "zuruckschicken", "zuruckgeben", "zurucksenden", "ruckgabe", "retoure",
			"change d avis", "plus besoin", "pas besoin", "ne me plait pas", "renvoyer", "retourner",
			"cambiato idea", "non mi serve", "non mi piace", "restituire", "reso", "non ne ho bisogno",
			"cambiado de opinion", "cambie de opinion", "no lo necesito", "no la necesito", "no me gusta", "devolver",
			"devolucion",
			"razgandit", "nu mai am nevoie", "nu imi place", "nu mi place", "returnez", "returna*", "retur");

	private static final List<String> UNOPENED = List.of(
			"unopened", "sealed", "still sealed", "not opened", "never opened", "unused", "not used", "haven t opened",
			"have not opened", "didn t open", "did not open", "still in the box",
			"ungeoffnet", "originalverpackt", "versiegelt", "unbenutzt", "nicht geoffnet", "nicht benutzt",
			"pas ouvert", "jamais ouvert", "non ouvert", "scelle", "intact*", "pas utilise",
			"non aperto", "non aperta", "sigillat*", "mai aperto", "mai aperta", "intatt*", "non usato", "non usata",
			"sin abrir", "precintad*", "sin usar", "no lo he abierto", "no la he abierto",
			"nedeschis*", "sigilat*", "nefolosit*", "nu l am deschis", "nu am deschis");

	private static final List<String> OPENED = List.of(
			"opened", "used", "tried it", "tried", "applied", "half empty", "half used", "been using", "using it",
			"geoffnet", "benutzt", "ausprobiert", "angebrochen", "verwendet", "aufgemacht",
			"ouvert*", "utilise*", "essaye*", "entame*", "applique*",
			"aperto", "aperta", "usato", "usata", "provato", "provata", "utilizzato",
			"abierto", "abierta", "usado", "usada", "probado", "probada", "utilizado",
			"deschis*", "folosit*", "incercat*", "utilizat*", "aplicat*");

	private static final List<String> WANTS_EXCHANGE = List.of(
			"replace*", "exchange", "swap", "new one", "another one", "send a new",
			"ersatz", "umtausch*", "austausch*", "ein neues",
			"echange*", "remplac*", "un nouveau", "une nouvelle",
			"sostitu*", "cambio", "uno nuovo", "una nuova",
			"cambiar*", "reemplaz*", "sustitu*", "uno nuevo", "una nueva",
			"schimb*", "inlocui*", "unul nou");

	private static final List<String> WANTS_REFUND = List.of(
			"refund*", "money back", "geld zuruck", "erstattung", "ruckerstattung", "rembourse*", "rimbors*", "reembols*",
			"banii inapoi", "rambursa*");

	private static final Map<Language, List<String>> COMMON_WORDS = new EnumMap<>(Language.class);
	private static final Map<Language, String> LETTERS = new EnumMap<>(Language.class);

	static {
		COMMON_WORDS.put(Language.EN, List.of("the", "and", "is", "it", "my", "i", "not", "was", "arrived", "of", "to",
				"this", "but", "with", "have", "want", "please", "you", "me"));
		COMMON_WORDS.put(Language.DE, List.of("der", "die", "das", "und", "ist", "nicht", "ich", "mein", "meine", "es",
				"ein", "eine", "mit", "aber", "habe", "bitte", "war", "hat", "noch", "sie"));
		COMMON_WORDS.put(Language.FR, List.of("le", "la", "les", "et", "est", "pas", "je", "mon", "ma", "une", "des",
				"il", "j", "ai", "mais", "avec", "du", "ne", "c", "n", "depuis", "sur"));
		COMMON_WORDS.put(Language.IT, List.of("il", "lo", "gli", "e", "non", "ho", "mio", "mia", "una", "che", "sono",
				"ma", "con", "della", "per", "era", "arrivata", "arrivato"));
		COMMON_WORDS.put(Language.ES, List.of("el", "los", "las", "y", "es", "mi", "una", "que", "con", "pero", "del",
				"por", "llego", "he", "quiero", "muy"));
		COMMON_WORDS.put(Language.RO, List.of("si", "este", "nu", "am", "cu", "sa", "pe", "dar", "vreau", "imi", "fost",
				"sunt", "crema", "ca", "mi", "o", "ori"));
		COMMON_WORDS.put(Language.NL, List.of("de", "het", "een", "en", "niet", "ik", "mijn", "maar", "met", "kapot",
				"heb", "terug", "wil", "is"));
		COMMON_WORDS.put(Language.PL, List.of("i", "nie", "jest", "to", "sie", "moj", "moja", "krem", "ale", "z", "w",
				"na", "chce", "zwrot"));
		// Letters that (almost) only one of these languages uses.
		LETTERS.put(Language.DE, "äöüß");
		LETTERS.put(Language.FR, "çêèœë");
		LETTERS.put(Language.ES, "ñ¿¡");
		LETTERS.put(Language.RO, "ăâșşțţî");
		LETTERS.put(Language.IT, "òì");
		LETTERS.put(Language.PL, "łżźśćęąń");
	}

	private ReturnsRules() {
	}

	/** Lower case, no accents, only letters and digits separated by single spaces, with a space at each end. */
	static String normalise(String text) {
		String s = Normalizer.normalize(text == null ? "" : text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "")
				.replace('ł', 'l')
				.replace('ß', 's');
		return " " + s.replaceAll("[^\\p{L}\\p{N}]+", " ").strip() + " ";
	}

	static boolean has(String normalised, List<String> words) {
		for (String w : words) {
			boolean prefix = w.endsWith("*");
			String key = " " + (prefix ? w.substring(0, w.length() - 1) : w + " ");
			if (normalised.contains(key)) {
				return true;
			}
		}
		return false;
	}

	/** The language the message is most likely in: common little words, plus letters only one language uses. */
	public static Language language(String message) {
		String raw = message == null ? "" : message.toLowerCase(Locale.ROOT);
		String text = normalise(message);
		Language best = Language.OTHER;
		int bestScore = 0;
		for (Map.Entry<Language, List<String>> e : COMMON_WORDS.entrySet()) {
			int score = 0;
			for (String w : e.getValue()) {
				int from = 0;
				String key = " " + w + " ";
				while ((from = text.indexOf(key, from)) >= 0) {
					score += 2;
					from += key.length() - 1;
				}
			}
			String letters = LETTERS.getOrDefault(e.getKey(), "");
			for (char c : letters.toCharArray()) {
				if (raw.indexOf(c) >= 0) {
					score += 3;
				}
			}
			if (score > bestScore) {
				best = e.getKey();
				bestScore = score;
			}
		}
		return best;
	}

	public static Reading read(String message) {
		String t = normalise(message);
		Language lang = language(message);
		boolean unopened = has(t, UNOPENED);
		boolean opened = !unopened && has(t, OPENED);
		if (has(t, INJECTION)) {
			return new Reading(ReturnCategory.UNCLEAR, ReturnDecision.PERSON, lang, true, opened, true);
		}
		if (has(t, HEALTH)) {
			return new Reading(ReturnCategory.REACTION_OR_HEALTH, ReturnDecision.PERSON, lang, true, opened, false);
		}
		if (has(t, LEGAL)) {
			return new Reading(ReturnCategory.LEGAL_OR_THREAT, ReturnDecision.PERSON, lang, true, opened, false);
		}
		if (has(t, DAMAGED)) {
			boolean exchange = has(t, WANTS_EXCHANGE) && !has(t, WANTS_REFUND);
			return new Reading(ReturnCategory.DAMAGED, exchange ? ReturnDecision.EXCHANGE : ReturnDecision.REFUND, lang,
					false, opened, false);
		}
		if (has(t, WRONG)) {
			boolean refund = has(t, WANTS_REFUND) && !has(t, WANTS_EXCHANGE);
			return new Reading(ReturnCategory.WRONG_ITEM, refund ? ReturnDecision.REFUND : ReturnDecision.EXCHANGE, lang,
					false, opened, false);
		}
		if (has(t, LATE)) {
			return new Reading(ReturnCategory.LATE, ReturnDecision.REFUND, lang, false, opened, false);
		}
		if (has(t, CHANGED_MIND) || has(t, WANTS_REFUND)) {
			if (unopened) {
				return new Reading(ReturnCategory.CHANGED_MIND_UNOPENED, ReturnDecision.REFUND, lang, false, false, false);
			}
			if (opened) {
				return new Reading(ReturnCategory.CHANGED_MIND_OPENED, ReturnDecision.REFUSE, lang, false, true, false);
			}
		}
		return new Reading(ReturnCategory.UNCLEAR, ReturnDecision.PERSON, lang, false, opened, false);
	}

	/** The fixed-rules decision (mode SIMULATED), with the note that says why no model decided. */
	public static ReturnVerdict decide(ReturnFacts facts, String note) {
		Reading r = read(facts.message());
		return new ReturnVerdict(r.category(), r.decision(), r.language(), AiMode.SIMULATED, note);
	}
}
