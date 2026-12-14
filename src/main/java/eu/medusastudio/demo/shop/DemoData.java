package eu.medusastudio.demo.shop;

import java.time.Clock;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.pipeline.EventHub;
import eu.medusastudio.demo.shop.model.Product;
import eu.medusastudio.demo.shop.repository.OrderRepository;
import eu.medusastudio.demo.shop.repository.ProductRepository;

/** Fills the shop at start-up, restocks it every hour and forgets old orders. */
@Component
public class DemoData implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DemoData.class);
	private static final Duration EVENTS_KEPT = Duration.ofHours(1);

	private final ProductRepository products;
	private final OrderRepository orders;
	private final EventHub hub;
	private final DemoProperties props;
	private final Clock clock;

	public DemoData(ProductRepository products, OrderRepository orders, EventHub hub, DemoProperties props, Clock clock) {
		this.products = products;
		this.orders = orders;
		this.hub = hub;
		this.props = props;
		this.clock = clock;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (products.count() == 0) {
			products.save(new Product("star-projector", "Galaxy star projector", 3999, 7, 3, "A-03"));
			products.save(new Product("slide-pack", "Extra slide pack", 1299, 40, 10, "B-11"));
			log.info("Demo shop stocked: 7 projectors, 40 slide packs");
		}
	}

	/** Every hour the shelves are full again, so the demo never runs out of stock for good. */
	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1H")
	@Transactional
	public void restock() {
		products.restockAll();
	}

	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1H")
	public void forgetOldOrders() {
		int removed = orders.deleteOlderThan(clock.instant().minus(props.window()));
		hub.forgetBefore(clock.instant().minus(EVENTS_KEPT));
		if (removed > 0) {
			log.info("Removed {} expired demo orders", removed);
		}
	}
}
