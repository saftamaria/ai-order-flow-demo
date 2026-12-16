package eu.medusastudio.demo.logistics;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.logistics.model.Batch;
import eu.medusastudio.demo.logistics.model.CareProduct;
import eu.medusastudio.demo.logistics.repository.BatchRepository;
import eu.medusastudio.demo.logistics.repository.CareProductRepository;
import eu.medusastudio.demo.logistics.repository.ShipmentRepository;

/**
 * Fills the 3PL warehouse at start-up, restocks it every hour and forgets old shipments. Meridian is a made-up
 * brand: the products, batches and dates exist only in this demo.
 *
 * Expiry dates are set relative to today, so the demo always has one batch that is too close to its date to send
 * abroad, one small old batch, and newer ones behind it.
 */
@Component
public class LogisticsData implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(LogisticsData.class);

	private final CareProductRepository products;
	private final BatchRepository batches;
	private final ShipmentRepository shipments;
	private final DemoProperties props;
	private final Clock clock;

	public LogisticsData(CareProductRepository products, BatchRepository batches, ShipmentRepository shipments,
			DemoProperties props, Clock clock) {
		this.products = products;
		this.batches = batches;
		this.shipments = shipments;
		this.props = props;
		this.clock = clock;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (products.count() > 0) {
			return;
		}
		LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
		products.save(new CareProduct("barrier-cream", "Barrier repair cream", "50 ml jar", 2400));
		products.save(new CareProduct("night-serum", "Night renewal serum", "30 ml bottle", 3200));
		products.save(new CareProduct("spf-fluid", "Daily SPF 50 fluid", "40 ml tube", 1900));

		batches.save(new Batch("BC-L1", "barrier-cream", today.plusDays(45), 6, "R1-02"));
		batches.save(new Batch("BC-L2", "barrier-cream", today.plusMonths(5), 4, "R1-03"));
		batches.save(new Batch("BC-L3", "barrier-cream", today.plusMonths(11), 40, "R1-04"));

		batches.save(new Batch("NS-L1", "night-serum", today.plusDays(60), 5, "R2-01"));
		batches.save(new Batch("NS-L2", "night-serum", today.plusMonths(4), 3, "R2-02"));
		batches.save(new Batch("NS-L3", "night-serum", today.plusMonths(10), 30, "R2-03"));

		batches.save(new Batch("SPF-L1", "spf-fluid", today.plusDays(70), 8, "R3-01"));
		batches.save(new Batch("SPF-L2", "spf-fluid", today.plusMonths(6), 5, "R3-02"));
		batches.save(new Batch("SPF-L3", "spf-fluid", today.plusMonths(14), 40, "R3-03"));
		log.info("Demo 3PL warehouse stocked: 3 products in 9 batches");
	}

	/** Every hour the shelves are full again, so the demo never runs out of fresh stock for good. */
	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1H")
	@Transactional
	public void restock() {
		batches.restockAll();
	}

	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1H")
	public void forgetOldShipments() {
		int removed = shipments.deleteOlderThan(clock.instant().minus(props.window()));
		if (removed > 0) {
			log.info("Removed {} expired demo shipments", removed);
		}
	}
}
