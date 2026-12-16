package eu.medusastudio.demo.hotel;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Service;

import eu.medusastudio.demo.core.pipeline.StepPublisher;
import eu.medusastudio.demo.core.pipeline.StepStatus;
import eu.medusastudio.demo.core.ratelimit.DemoKind;
import eu.medusastudio.demo.core.ratelimit.TryLimiter;
import eu.medusastudio.demo.hotel.ai.GuestRequestFacts;
import eu.medusastudio.demo.hotel.model.Booking;
import eu.medusastudio.demo.hotel.model.BookingStatus;
import eu.medusastudio.demo.hotel.repository.BookingRepository;
import eu.medusastudio.demo.hotel.steps.BookingValidator;
import eu.medusastudio.demo.hotel.web.BookingRequest;

/**
 * Steps 1-3 happen while the browser waits for the answer to POST /api/bookings. Then the booking is handed to the
 * BookingPipeline, which runs steps 4-11 in the background and reports each one live.
 */
@Service
public class BookingService {

	public record Placed(String bookingId, int remaining) {
	}

	private final AtomicInteger nextId = new AtomicInteger(1000);

	private final BookingValidator validator;
	private final BookingRepository bookings;
	private final TryLimiter limiter;
	private final BookingPipeline pipeline;
	private final StepPublisher steps;
	private final Clock clock;

	public BookingService(BookingValidator validator, BookingRepository bookings, TryLimiter limiter,
			BookingPipeline pipeline, StepPublisher steps, Clock clock) {
		this.validator = validator;
		this.bookings = bookings;
		this.limiter = limiter;
		this.pipeline = pipeline;
		this.steps = steps;
		this.clock = clock;
	}

	public Placed place(BookingRequest request, String ipHash) {
		// Step 2 first: a date in the past or too many guests must not cost the visitor a try.
		BookingValidator.Valid v = validator.validate(request);
		int remaining = limiter.consume(ipHash, DemoKind.HOTEL);

		String id = "BOOK-" + nextId.incrementAndGet();
		Booking booking = bookings.save(new Booking(id, v.roomType(), v.checkIn(), request.nights(), request.guests(),
				v.options(), v.channel(), request.guestName().strip(), GuestRequestFacts.clean(request.specialRequest()),
				clock.instant()));

		Map<String, Object> body = new LinkedHashMap<>();
		body.put("channel", v.channel().label());
		body.put("roomType", v.roomType().id());
		body.put("checkIn", v.checkIn().toString());
		body.put("nights", request.nights());
		body.put("guests", request.guests());
		body.put("options", v.options().stream().map(o -> o.id()).toList());
		body.put("guestName", booking.getGuestName());
		body.put("specialRequest", booking.getSpecialRequest());
		steps.publish(id, HotelStep.RECEIVED, StepStatus.DONE,
				"A booking for a " + v.roomType().label().toLowerCase() + " came in through " + v.channel().label()
						+ ". The server turned it into a Java object and gave it the number " + id + ".",
				"POST /api/bookings with a JSON body. Spring reads it into the record BookingRequest (Jackson does the "
						+ "conversion). Whatever the channel, the booking arrives in the same shape: in a real hotel a "
						+ "channel manager translates Booking.com and Expedia into it. The controller answers 201 Created.",
				body, null);

		Map<String, Object> valid = new LinkedHashMap<>();
		valid.put("room", v.roomType().label());
		valid.put("checkIn", v.checkIn().toString());
		valid.put("checkOut", v.checkIn().plusDays(request.nights()).toString());
		valid.put("nights", request.nights());
		valid.put("guests", request.guests() + " of at most " + v.roomType().capacity());
		valid.put("valid", true);
		steps.publish(id, HotelStep.VALIDATED, StepStatus.DONE,
				"The booking makes sense: the arrival is in the future, " + request.nights()
						+ (request.nights() == 1 ? " night" : " nights") + ", and " + request.guests()
						+ (request.guests() == 1 ? " guest fits" : " guests fit") + " in a " + v.roomType().label().toLowerCase() + ".",
				"@Valid checks the annotations on BookingRequest (@NotBlank, @Min(1), @Max(7), @Size(max = 280) on the "
						+ "request). BookingValidator then checks what needs the hotel's data: the room type exists, the date "
						+ "is bookable, the guests fit. Any problem stops here with HTTP 400 and costs no try.",
				valid, null);
		steps.publish(id, HotelStep.SAVED, StepStatus.DONE,
				"The booking is written into the database with the status RECEIVED.",
				"BookingRepository.save(booking): Spring Data JPA, with Hibernate underneath, writes INSERT INTO bookings "
						+ "(...) VALUES (...). The repository is only an interface; Spring writes the code for it.",
				Map.of("table", "bookings", "id", id, "status", BookingStatus.RECEIVED.name()), null);

		pipeline.start(id);
		return new Placed(id, remaining);
	}
}
