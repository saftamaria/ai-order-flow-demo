package eu.medusastudio.demo.logistics.web;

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
import eu.medusastudio.demo.logistics.ShipmentService;
import eu.medusastudio.demo.logistics.model.Shipment;
import eu.medusastudio.demo.logistics.repository.ShipmentRepository;

/** Step 1 lives here: the HTTP door of the logistics demo. */
@RestController
@RequestMapping("/api/shipments")
public class ShipmentController {

	public record Created(String shipmentId, int remaining) {
	}

	/** No name, postcode or message here: only what the panel needs to catch up. */
	public record ShipmentView(String shipmentId, String productId, int quantity, String destination, String status,
			String decision, String aiMode, String tracking, Instant createdAt, Instant finishedAt, List<StepEvent> steps) {
	}

	private final ShipmentService service;
	private final ShipmentRepository shipments;
	private final EventHub hub;
	private final TryLimiter limiter;
	private final ClientIpResolver ipResolver;

	public ShipmentController(ShipmentService service, ShipmentRepository shipments, EventHub hub, TryLimiter limiter,
			ClientIpResolver ipResolver) {
		this.service = service;
		this.shipments = shipments;
		this.hub = hub;
		this.limiter = limiter;
		this.ipResolver = ipResolver;
	}

	/** POST /api/shipments: @Valid runs the checks on ShipmentRequest before this method is even called. */
	@PostMapping
	public ResponseEntity<Created> create(@Valid @RequestBody ShipmentRequest request, HttpServletRequest http) {
		ShipmentService.Placed placed = service.place(request, limiter.fingerprint(ipResolver.resolve(http)));
		return ResponseEntity.created(URI.create("/api/shipments/" + placed.shipmentId()))
				.body(new Created(placed.shipmentId(), placed.remaining()));
	}

	@GetMapping("/{id}")
	public ShipmentView get(@PathVariable String id) {
		Shipment s = shipments.findById(id).orElseThrow(() -> new ShipmentNotFoundException(id));
		return new ShipmentView(s.getId(), s.getProductId(), s.getQuantity(), s.getDestination().name(),
				s.getStatus().name(), s.getDecision() == null ? null : s.getDecision().name(),
				s.getAiMode() == null ? null : s.getAiMode().name(), s.getTracking(), s.getCreatedAt(), s.getFinishedAt(),
				hub.eventsOf(id));
	}

	/** The live stream of steps (text/event-stream). The browser reads it with new EventSource(url). */
	@GetMapping(path = "/{id}/events", produces = "text/event-stream")
	public SseEmitter events(@PathVariable String id) {
		if (!shipments.existsById(id)) {
			throw new ShipmentNotFoundException(id);
		}
		return hub.subscribe(id);
	}
}
