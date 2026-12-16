package eu.medusastudio.demo.logistics.steps;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.logistics.Destination;
import eu.medusastudio.demo.logistics.LocalMoney;
import eu.medusastudio.demo.logistics.model.Shipment;
import eu.medusastudio.demo.logistics.repository.ShipmentRepository;

/**
 * The last line of step 11: what the business earned in one country, net of VAT (which belongs to the tax office)
 * and of refunds. It adds up every finished demo shipment to that country still kept (24 hours), not only yours:
 * counts and sums, nothing personal.
 */
@Component
public class CountryReport {

	private final ShipmentRepository shipments;

	public CountryReport(ShipmentRepository shipments) {
		this.shipments = shipments;
	}

	public Map<String, Object> of(Destination d) {
		List<Shipment> done = shipments.findByDestinationAndFinishedAtIsNotNull(d);
		long refunds = done.stream().filter(s -> s.getRefundedMinor() > 0).count();
		long net = done.stream().filter(s -> s.getRefundedMinor() == 0).mapToLong(Shipment::getNetMinor).sum();
		long vat = done.stream().filter(s -> s.getRefundedMinor() == 0).mapToLong(Shipment::getVatMinor).sum();
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("country", d.countryName());
		m.put("orders", done.size());
		m.put("refunded", refunds);
		m.put("netRevenue", LocalMoney.format(net, d.currency()));
		m.put("vatToReport", LocalMoney.format(vat, d.currency()));
		m.put("line", d.countryName() + ", last 24 h of demo orders: " + done.size() + (done.size() == 1 ? " order" : " orders")
				+ ", " + refunds + " refunded, net revenue " + LocalMoney.format(net, d.currency()) + ", VAT to report "
				+ LocalMoney.format(vat, d.currency()) + ".");
		return m;
	}
}
