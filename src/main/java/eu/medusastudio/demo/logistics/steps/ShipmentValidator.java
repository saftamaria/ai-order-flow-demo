package eu.medusastudio.demo.logistics.steps;

import java.util.Locale;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.logistics.Destination;
import eu.medusastudio.demo.logistics.model.CareProduct;
import eu.medusastudio.demo.logistics.repository.CareProductRepository;
import eu.medusastudio.demo.logistics.web.ShipmentRequest;

/**
 * Step 2. The simple checks (quantity 1-5, a name, a message) are annotations on ShipmentRequest and run before
 * the controller. Here come the checks that need knowledge: does the product exist, do we ship to that country,
 * and does the postcode look like a postcode of that country? A wrong order stops here and costs no try.
 */
@Component
public class ShipmentValidator {

	public record Checked(CareProduct product, Destination destination, String postcode, String message) {
	}

	private final CareProductRepository products;

	public ShipmentValidator(CareProductRepository products) {
		this.products = products;
	}

	public Checked validate(ShipmentRequest r) {
		CareProduct product = products.findById(r.productId())
				.orElseThrow(() -> new InvalidShipmentException("productId", "This product does not exist in the demo store."));
		Destination d = Destination.fromCode(r.destination())
				.orElseThrow(() -> new InvalidShipmentException("destination", "The demo store does not ship to that country."));
		String postcode = r.postcode().strip().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
		if (!d.acceptsPostcode(postcode)) {
			throw new InvalidShipmentException("postcode",
					"That does not look like a postcode in " + d.countryName() + ": use " + d.postcodeHint() + ".");
		}
		return new Checked(product, d, postcode, clean(r.returnMessage()));
	}

	/** No control characters, single spaces: the message is stored and shown as plain text, nothing else. */
	static String clean(String message) {
		return message.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").strip();
	}
}
