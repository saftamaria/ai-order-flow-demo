package eu.medusastudio.demo.logistics.steps;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import eu.medusastudio.demo.logistics.Destination;
import eu.medusastudio.demo.logistics.LocalMoney;
import eu.medusastudio.demo.logistics.model.CareProduct;

/**
 * Step 5. Selling to consumers in another EU country, the seller charges the VAT of the customer's country and
 * reports it in one quarterly return (the EU One-Stop Shop, OSS). The UK is outside the EU: for parcels up to
 * £135 the seller charges UK VAT at checkout.
 *
 * Prices are kept in euro cents before VAT. The invoice converts them to the customer's currency, then adds VAT,
 * rounding half up once at each step, in whole minor units. Rates and exchange rates are illustrative.
 */
@Service
public class InvoiceService {

	/** The UK rule above applies up to this many pence. */
	static final long UK_LOW_VALUE_PENCE = 13500;

	public record Invoice(String currency, long netMinor, long vatMinor, long totalMinor, int vatPercent, String scheme) {

		public String total() {
			return LocalMoney.format(totalMinor, currency);
		}
	}

	public Invoice invoice(CareProduct product, int quantity, Destination d) {
		long netEuroCents = product.getPriceEuroCents() * quantity;
		long net = LocalMoney.fromEuroCents(netEuroCents, d);
		long vat = LocalMoney.percentOf(net, d.vatRate());
		String scheme;
		if (d == Destination.NL) {
			scheme = "Domestic sale: the 3PL warehouse is in the Netherlands, so Dutch VAT.";
		}
		else if (d.inEu()) {
			scheme = "EU One-Stop Shop (OSS): VAT of the customer's country, reported in one quarterly return.";
		}
		else if (net <= UK_LOW_VALUE_PENCE) {
			scheme = "UK VAT charged by the seller at checkout: the parcel is worth £135 or less.";
		}
		else {
			scheme = "Over £135: UK import VAT is normally paid at the border. The demo still shows it on the invoice.";
		}
		return new Invoice(d.currency(), net, vat, net + vat, d.vatPercent(), scheme);
	}

	public Map<String, Object> data(Invoice inv, CareProduct product, int quantity, Destination d) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("product", product.getName());
		m.put("quantity", quantity);
		m.put("unitPriceBeforeVat", LocalMoney.format(product.getPriceEuroCents(), "EUR"));
		m.put("currency", inv.currency());
		if (!"EUR".equals(inv.currency())) {
			m.put("exchangeRate", "1 EUR = " + d.perEuro().toPlainString() + " " + inv.currency() + " (illustrative)");
		}
		m.put("net", LocalMoney.format(inv.netMinor(), inv.currency()));
		m.put("vatRate", inv.vatPercent() + "% (" + d.countryName() + ", illustrative)");
		m.put("vat", LocalMoney.format(inv.vatMinor(), inv.currency()));
		m.put("total", inv.total());
		m.put("minorUnits", Map.of("net", inv.netMinor(), "vat", inv.vatMinor(), "total", inv.totalMinor()));
		m.put("scheme", inv.scheme());
		return m;
	}
}
