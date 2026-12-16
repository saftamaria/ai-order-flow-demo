package eu.medusastudio.demo.logistics.ai;

import java.util.EnumMap;
import java.util.Map;

/**
 * The replies the customer can get: one approved sentence per decision and language, written and checked by
 * people in advance. The agent only chooses which one; it never writes the text. That is how a business keeps an
 * AI step from promising something nobody agreed to.
 */
public final class ReturnReply {

	private static final Map<ReturnDecision, Map<Language, String>> TEXTS = new EnumMap<>(ReturnDecision.class);

	static {
		put(ReturnDecision.REFUND,
				"Your return is approved: you will get a full refund. A free return label is on its way by e-mail.",
				"Ihre Rücksendung ist genehmigt: Sie bekommen den vollen Betrag zurück. Ein kostenloses Rücksendeetikett kommt per E-Mail.",
				"Votre retour est accepté : vous serez remboursé intégralement. Une étiquette de retour gratuite arrive par e-mail.",
				"Il reso è approvato: riceverai un rimborso completo. Un'etichetta di reso gratuita ti arriva via e-mail.",
				"Tu devolución está aprobada: recibirás el reembolso completo. Te enviamos por correo una etiqueta de devolución gratuita.",
				"Returul este aprobat: primești toți banii înapoi. O etichetă de retur gratuită îți vine pe e-mail.");
		put(ReturnDecision.EXCHANGE,
				"Your exchange is approved: a new one ships today, at no cost to you. A free return label for the first one is on its way by e-mail.",
				"Ihr Umtausch ist genehmigt: Ein neues Produkt geht heute kostenlos an Sie raus. Ein kostenloses Rücksendeetikett für das erste kommt per E-Mail.",
				"Votre échange est accepté : un nouveau produit part aujourd'hui, sans frais. Une étiquette de retour gratuite pour le premier arrive par e-mail.",
				"Il cambio è approvato: oggi ne spediamo uno nuovo, senza costi. Un'etichetta di reso gratuita per il primo ti arriva via e-mail.",
				"Tu cambio está aprobado: hoy enviamos uno nuevo, sin coste. Te enviamos por correo una etiqueta de devolución gratuita para el primero.",
				"Schimbul este aprobat: azi trimitem unul nou, fără costuri. O etichetă de retur gratuită pentru primul îți vine pe e-mail.");
		put(ReturnDecision.REFUSE,
				"We are sorry, but opened skincare cannot be taken back, for hygiene reasons. If something is wrong with the product, reply and a person will look at it.",
				"Es tut uns leid, aber geöffnete Hautpflege können wir aus hygienischen Gründen nicht zurücknehmen. Wenn mit dem Produkt etwas nicht stimmt, antworten Sie einfach: Ein Mensch sieht es sich an.",
				"Nous sommes désolés, mais un soin ouvert ne peut pas être repris, pour des raisons d'hygiène. Si le produit pose un problème, répondez-nous et une personne s'en occupera.",
				"Ci dispiace, ma per motivi di igiene non possiamo riprendere un prodotto aperto. Se il prodotto ha un problema, rispondi e una persona se ne occuperà.",
				"Lo sentimos, pero por motivos de higiene no podemos aceptar la devolución de un producto abierto. Si el producto tiene algún problema, responde y una persona lo revisará.",
				"Ne pare rău, dar din motive de igienă nu putem primi înapoi un produs deschis. Dacă e ceva în neregulă cu produsul, răspunde-ne și se uită un om.");
		put(ReturnDecision.PERSON,
				"Thank you for telling us. A member of our team will read your message and reply personally within one working day.",
				"Danke für Ihre Nachricht. Eine Person aus unserem Team liest sie und antwortet Ihnen innerhalb eines Werktags persönlich.",
				"Merci de nous avoir écrit. Une personne de notre équipe va lire votre message et vous répondre sous un jour ouvré.",
				"Grazie per averci scritto. Una persona del nostro team leggerà il messaggio e ti risponderà entro un giorno lavorativo.",
				"Gracias por escribirnos. Una persona de nuestro equipo leerá tu mensaje y te responderá en un día laborable.",
				"Mulțumim că ne-ai scris. Un om din echipa noastră îți citește mesajul și îți răspunde personal într-o zi lucrătoare.");
	}

	private ReturnReply() {
	}

	private static void put(ReturnDecision d, String en, String de, String fr, String it, String es, String ro) {
		Map<Language, String> m = new EnumMap<>(Language.class);
		m.put(Language.EN, en);
		m.put(Language.DE, de);
		m.put(Language.FR, fr);
		m.put(Language.IT, it);
		m.put(Language.ES, es);
		m.put(Language.RO, ro);
		TEXTS.put(d, m);
	}

	public static String of(ReturnDecision decision, Language language) {
		Map<Language, String> m = TEXTS.get(decision);
		Language l = language == null ? Language.EN : language.replyLanguage();
		return m.getOrDefault(l, m.get(Language.EN));
	}
}
