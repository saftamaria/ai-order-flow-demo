package eu.medusastudio.demo.shop.web;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import eu.medusastudio.demo.core.pipeline.EventHub;
import eu.medusastudio.demo.core.pipeline.StepEvent;
import eu.medusastudio.demo.core.ratelimit.ClientIpResolver;
import eu.medusastudio.demo.core.ratelimit.TryLimiter;
import eu.medusastudio.demo.shop.OrderService;
import eu.medusastudio.demo.shop.model.DemoOrder;
import eu.medusastudio.demo.shop.repository.OrderRepository;

/** Step 1 lives here: the HTTP door of the shop. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

	public record Created(String orderId, int remaining) {
	}

	public record OrderView(String orderId, String productId, int quantity, String status, String decision,
			String aiMode, int reserved, String awb, Instant createdAt, Instant finishedAt, List<StepEvent> steps) {
	}

	private final OrderService service;
	private final OrderRepository orders;
	private final EventHub hub;
	private final TryLimiter limiter;
	private final ClientIpResolver ipResolver;

	public OrderController(OrderService service, OrderRepository orders, EventHub hub, TryLimiter limiter,
			ClientIpResolver ipResolver) {
		this.service = service;
		this.orders = orders;
		this.hub = hub;
		this.limiter = limiter;
		this.ipResolver = ipResolver;
	}

	/** POST /api/orders: @Valid runs the checks on OrderRequest before this method is even called. */
	@PostMapping
	public ResponseEntity<Created> create(@Valid @RequestBody OrderRequest request, HttpServletRequest http) {
		OrderService.Placed placed = service.place(request, limiter.fingerprint(ipResolver.resolve(http)));
		return ResponseEntity.created(URI.create("/api/orders/" + placed.orderId()))
				.body(new Created(placed.orderId(), placed.remaining()));
	}

	@GetMapping("/{id}")
	public OrderView get(@PathVariable String id) {
		DemoOrder o = orders.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
		return new OrderView(o.getId(), o.getProductId(), o.getQuantity(), o.getStatus().name(),
				o.getDecision() == null ? null : o.getDecision().name(),
				o.getAiMode() == null ? null : o.getAiMode().name(), o.getReserved(), o.getAwb(), o.getCreatedAt(),
				o.getFinishedAt(), hub.eventsOf(id));
	}

	/** The live stream of steps (text/event-stream). The browser reads it with new EventSource(url). */
	@GetMapping(path = "/{id}/events", produces = "text/event-stream")
	public SseEmitter events(@PathVariable String id) {
		if (!orders.existsById(id)) {
			throw new OrderNotFoundException(id);
		}
		return hub.subscribe(id);
	}
}
