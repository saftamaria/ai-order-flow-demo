package eu.medusastudio.demo.hotel.web;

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
import eu.medusastudio.demo.hotel.BookingService;
import eu.medusastudio.demo.hotel.model.Booking;
import eu.medusastudio.demo.hotel.repository.BookingRepository;

/** Step 1 lives here: the HTTP door of the hotel. The LimitInterceptor has already checked the tries left. */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

	public record Created(String bookingId, int remaining) {
	}

	public record BookingView(String bookingId, String roomType, String checkIn, int nights, int guests, String channel,
			String status, String requestCategory, String guestAction, String aiMode, String roomNumber,
			long stayTotalCents, Instant createdAt, Instant finishedAt, List<StepEvent> steps) {
	}

	private final BookingService service;
	private final BookingRepository bookings;
	private final EventHub hub;
	private final TryLimiter limiter;
	private final ClientIpResolver ipResolver;

	public BookingController(BookingService service, BookingRepository bookings, EventHub hub, TryLimiter limiter,
			ClientIpResolver ipResolver) {
		this.service = service;
		this.bookings = bookings;
		this.hub = hub;
		this.limiter = limiter;
		this.ipResolver = ipResolver;
	}

	/** POST /api/bookings: @Valid runs the checks on BookingRequest before this method is even called. */
	@PostMapping
	public ResponseEntity<Created> create(@Valid @RequestBody BookingRequest request, HttpServletRequest http) {
		BookingService.Placed placed = service.place(request, limiter.fingerprint(ipResolver.resolve(http)));
		return ResponseEntity.created(URI.create("/api/bookings/" + placed.bookingId()))
				.body(new Created(placed.bookingId(), placed.remaining()));
	}

	@GetMapping("/{id}")
	public BookingView get(@PathVariable String id) {
		Booking b = bookings.findById(id).orElseThrow(() -> new BookingNotFoundException(id));
		return new BookingView(b.getId(), b.getRoomType().id(), b.getCheckIn().toString(), b.getNights(), b.getGuests(),
				b.getChannel().id(), b.getStatus().name(), name(b.getRequestCategory()), name(b.getGuestAction()),
				name(b.getAiMode()), b.getRoomNumber(), b.getStayTotalCents(), b.getCreatedAt(), b.getFinishedAt(),
				hub.eventsOf(id));
	}

	/** The live stream of steps (text/event-stream). The browser reads it with new EventSource(url). */
	@GetMapping(path = "/{id}/events", produces = "text/event-stream")
	public SseEmitter events(@PathVariable String id) {
		if (!bookings.existsById(id)) {
			throw new BookingNotFoundException(id);
		}
		return hub.subscribe(id);
	}

	private static String name(Enum<?> e) {
		return e == null ? null : e.name();
	}
}
