package eu.medusastudio.demo.shop.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.ratelimit.TryLimiter;
import eu.medusastudio.demo.core.ai.AiBudget;
import eu.medusastudio.demo.shop.repository.OrderRepository;
import eu.medusastudio.demo.shop.repository.ProductRepository;

/** Numbers for the owner only. Switched off (404) while demo.admin-key is empty. */
@RestController
public class AdminController {

	private final DemoProperties props;
	private final TryLimiter limiter;
	private final OrderRepository orders;
	private final ProductRepository products;
	private final Clock clock;
	private final AiBudget budget;

	public AdminController(DemoProperties props, TryLimiter limiter, OrderRepository orders, ProductRepository products,
			Clock clock, AiBudget budget) {
		this.budget = budget;
		this.props = props;
		this.limiter = limiter;
		this.orders = orders;
		this.products = products;
		this.clock = clock;
	}

	@GetMapping("/api/admin/stats")
	public ResponseEntity<Map<String, Object>> stats(@RequestHeader(name = "X-Admin-Key", required = false) String key) {
		String expected = props.adminKey();
		if (expected == null || expected.isBlank()) {
			return ResponseEntity.notFound().build();
		}
		// Constant-time comparison: the answer time does not reveal how many characters were right.
		if (key == null || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
				key.getBytes(StandardCharsets.UTF_8))) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		Map<String, Object> s = new LinkedHashMap<>();
		s.put("ordersInWindow", orders.countByCreatedAtAfter(clock.instant().minus(props.window())));
		s.put("triesInWindow", limiter.usedInWindow());
		s.put("aiCallsToday", budget.usedToday());
		s.put("aiDailyCap", budget.cap());
		s.put("aiEnabled", props.aiEnabled());
		Map<String, Integer> stock = new LinkedHashMap<>();
		products.findAll().forEach(p -> stock.put(p.getId(), p.getQuantity()));
		s.put("stock", stock);
		return ResponseEntity.ok(s);
	}
}
