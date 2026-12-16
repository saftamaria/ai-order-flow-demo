package eu.medusastudio.demo.logistics.web;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import eu.medusastudio.demo.logistics.Destination;
import eu.medusastudio.demo.logistics.repository.BatchRepository;
import eu.medusastudio.demo.logistics.repository.CareProductRepository;
import eu.medusastudio.demo.logistics.steps.BatchService;

/** What the store page needs: the products with their batches, and the countries with their VAT and currency. */
@RestController
public class LogisticsCatalogController {

	public record BatchView(String code, String expiry, int quantity, String location, boolean shippable) {
	}

	public record ProductView(String id, String name, String size, long priceEuroCents, List<BatchView> batches) {
	}

	public record DestinationView(String code, String name, String currency, int vatPercent, boolean inEu,
			String postcodeExample, String postcodeHint) {
	}

	public record Catalog(List<ProductView> products, List<DestinationView> destinations, int minShelfLifeDays) {
	}

	private final CareProductRepository products;
	private final BatchRepository batches;
	private final Clock clock;

	public LogisticsCatalogController(CareProductRepository products, BatchRepository batches, Clock clock) {
		this.products = products;
		this.batches = batches;
		this.clock = clock;
	}

	@GetMapping("/api/logistics/catalog")
	public Catalog catalog() {
		LocalDate cutoff = LocalDate.now(clock.withZone(ZoneOffset.UTC)).plusDays(BatchService.MIN_SHELF_LIFE_DAYS);
		List<ProductView> ps = products.findAll().stream()
				.map(p -> new ProductView(p.getId(), p.getName(), p.getSize(), p.getPriceEuroCents(),
						batches.findByProductIdOrderByExpiryAsc(p.getId()).stream()
								.map(b -> new BatchView(b.getCode(), b.getExpiry().toString(), b.getQuantity(),
										b.getLocation(), !b.getExpiry().isBefore(cutoff)))
								.toList()))
				.toList();
		List<DestinationView> ds = Arrays.stream(Destination.values())
				.map(d -> new DestinationView(d.name(), d.countryName(), d.currency(), d.vatPercent(), d.inEu(),
						d.postcodeExample(), d.postcodeHint()))
				.toList();
		return new Catalog(ps, ds, BatchService.MIN_SHELF_LIFE_DAYS);
	}
}
