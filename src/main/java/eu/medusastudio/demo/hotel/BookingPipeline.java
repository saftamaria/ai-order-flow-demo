package eu.medusastudio.demo.hotel;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.pipeline.StepPublisher;
import eu.medusastudio.demo.core.pipeline.StepStatus;
import eu.medusastudio.demo.hotel.ai.GuestAction;
import eu.medusastudio.demo.hotel.ai.GuestDecision;
import eu.medusastudio.demo.hotel.ai.GuestRequestFacts;
import eu.medusastudio.demo.hotel.ai.HotelExtra;
import eu.medusastudio.demo.hotel.ai.HotelRules;
import eu.medusastudio.demo.hotel.catalog.Channel;
import eu.medusastudio.demo.hotel.catalog.HotelMoney;
import eu.medusastudio.demo.hotel.catalog.RoomType;
import eu.medusastudio.demo.hotel.model.Booking;
import eu.medusastudio.demo.hotel.model.BookingStatus;
import eu.medusastudio.demo.hotel.repository.BookingRepository;
import eu.medusastudio.demo.hotel.steps.AvailabilityService;
import eu.medusastudio.demo.hotel.steps.AvailabilityService.Hold;
import eu.medusastudio.demo.hotel.steps.AvailabilityService.NightFullException;
import eu.medusastudio.demo.hotel.steps.CheckoutSimulator;
import eu.medusastudio.demo.hotel.steps.DepositSimulator;
import eu.medusastudio.demo.hotel.steps.GuestRequestAgent;
import eu.medusastudio.demo.hotel.steps.HousekeepingPlanner;
import eu.medusastudio.demo.hotel.steps.RevenueReport;
import eu.medusastudio.demo.hotel.steps.StayPricer;
import eu.medusastudio.demo.hotel.steps.SupplyService;

/**
 * Steps 4-11 of a booking, one after the other, on a virtual thread (a very light Java 21 thread), so the HTTP
 * request that made the booking is already answered. Each step reports RUNNING, then DONE, WARNING or SKIPPED.
 * Steps 9 and 10 jump ahead in time: they show what happens on the days of the stay, worked out now.
 */
@Component
public class BookingPipeline implements AutoCloseable {

	private static final Logger log = LoggerFactory.getLogger(BookingPipeline.class);

	private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

	private final BookingRepository bookings;
	private final AvailabilityService availability;
	private final SupplyService supplies;
	private final StayPricer pricer;
	private final GuestRequestAgent agent;
	private final DepositSimulator deposit;
	private final HousekeepingPlanner housekeeping;
	private final CheckoutSimulator checkout;
	private final RevenueReport revenue;
	private final StepPublisher steps;
	private final DemoProperties props;
	private final Clock clock;

	public BookingPipeline(BookingRepository bookings, AvailabilityService availability, SupplyService supplies,
			StayPricer pricer, GuestRequestAgent agent, DepositSimulator deposit, HousekeepingPlanner housekeeping,
			CheckoutSimulator checkout, RevenueReport revenue, StepPublisher steps, DemoProperties props, Clock clock) {
		this.bookings = bookings;
		this.availability = availability;
		this.supplies = supplies;
		this.pricer = pricer;
		this.agent = agent;
		this.deposit = deposit;
		this.housekeeping = housekeeping;
		this.checkout = checkout;
		this.revenue = revenue;
		this.steps = steps;
		this.props = props;
		this.clock = clock;
	}

	public CompletableFuture<Void> start(String bookingId) {
		return CompletableFuture.runAsync(() -> {
			try {
				run(bookingId);
			}
			catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			catch (RuntimeException e) {
				log.error("Booking {} failed", bookingId, e);
				fail(bookingId);
			}
		}, executor);
	}

	private void run(String id) throws InterruptedException {
		Booking b = bookings.findById(id).orElseThrow();
		RoomType requested = b.getRoomType();

		// 4. Room blocked on every channel
		pause();
		steps.running(id, HotelStep.ROOM_BLOCKED, "Looking at the room calendar for " + nights(b.getNights()) + "...");
		pause();
		Hold hold = null;
		NightFullException full = null;
		try {
			hold = availability.block(requested, b.getCheckIn(), b.getNights());
		}
		catch (NightFullException e) {
			full = e;
			for (RoomType alt : availability.alternatives(requested, b.getGuests())) {
				try {
					hold = availability.block(alt, b.getCheckIn(), b.getNights());
					break;
				}
				catch (NightFullException next) {
					// try the next room type
				}
			}
		}
		if (hold == null) {
			waitingList(b, full);
			return;
		}
		b.setRoomType(hold.roomType());
		b.setStatus(BookingStatus.ROOM_BLOCKED);
		bookings.save(b);
		boolean swapped = hold.roomType() != requested;
		Map<String, Object> roomData = new LinkedHashMap<>();
		roomData.put("sql", "UPDATE room_nights SET rooms_left = rooms_left - 1 WHERE room_type = '" + hold.roomType().name()
				+ "' AND night = ? AND rooms_left >= 1");
		roomData.put("roomType", hold.roomType().label());
		if (swapped) {
			roomData.put("requested", requested.label() + " (full on " + full.getNight() + ")");
		}
		roomData.put("nights", hold.nights().stream()
				.map(n -> Map.of("night", n.night().toString(), "before", n.before(), "after", n.after())).toList());
		roomData.put("closedOn", List.of(Channel.WEBSITE.label(), Channel.BOOKING.label(), Channel.EXPEDIA.label()));
		int lastLeft = hold.nights().stream().mapToInt(AvailabilityService.NightBlocked::after).min().orElse(0);
		steps.publish(id, HotelStep.ROOM_BLOCKED, swapped ? StepStatus.WARNING : StepStatus.DONE,
				(swapped
						? "No " + requested.label().toLowerCase() + " was left on " + full.getNight() + ", so a "
								+ hold.roomType().label().toLowerCase() + " that fits " + guests(b.getGuests())
								+ " is held instead, and the guest is asked to confirm. "
						: "A " + hold.roomType().label().toLowerCase() + " is held for all " + nights(b.getNights()) + ". ")
						+ "The hotel website, Booking.com and Expedia now all show one room fewer on those nights"
						+ (lastLeft == 0 ? "; on the fullest night it was the last one." : "."),
				"AvailabilityService.block() is @Transactional: one guarded UPDATE per night (WHERE rooms_left >= 1). If any "
						+ "night is full, an exception rolls back the nights already taken, so a stay is held whole or not at "
						+ "all. Every channel sells from this same row, so there is nothing to copy between them: the last "
						+ "room cannot be sold twice.",
				roomData, null);

		// 5. Supplies set aside
		pause();
		steps.running(id, HotelStep.SUPPLIES_RESERVED, "Counting towels, bed linen and toiletries for every night...");
		pause();
		SupplyService.Reservation res = supplies.reserve(
				SupplyService.plan(b.getRoomType(), b.getGuests(), b.getNights(), b.getOptions()));
		b.setStatus(BookingStatus.SUPPLIES_RESERVED);
		bookings.save(b);
		Map<String, Object> supplyData = new LinkedHashMap<>();
		supplyData.put("setAside", res.lines());
		if (!res.refills().isEmpty()) {
			supplyData.put("refillsAskedFor", res.refills());
		}
		String supplyText = res.lines().stream().map(l -> l.needed() + " " + l.supply().toLowerCase())
				.reduce((x, y) -> x + ", " + y).orElse("") + " set aside for the stay."
				+ (res.shortOfSomething() ? " The store room was short; the rest comes with the next refill." : "")
				+ (res.refills().isEmpty() ? ""
						: " " + res.refills().get(0).supply() + " fell below " + res.refills().get(0).threshold() + ": "
								+ res.refills().get(0).askWho() + " asked for " + res.refills().get(0).askFor() + " more.");
		steps.publish(id, HotelStep.SUPPLIES_RESERVED,
				res.shortOfSomething() || !res.refills().isEmpty() ? StepStatus.WARNING : StepStatus.DONE, supplyText,
				"SupplyService.plan() turns the house standards into numbers (guests × nights, beds × linen changes), then "
						+ "reserve() takes them from the table hotel_supplies with the same guarded UPDATE as the rooms. Below "
						+ "a threshold, it asks the laundry or the supplier for a refill.",
				supplyData, null);

		// 6. Stay costed
		pause();
		steps.running(id, HotelStep.STAY_COSTED, "Adding up the nights, the options and the city tax...");
		pause();
		StayPricer.Quote quote = pricer.price(b.getRoomType(), b.getCheckIn(), b.getNights(), b.getGuests(), b.getOptions());
		b.costed(quote.totalCents(), quote.cityTax().totalCents());
		b.setStatus(BookingStatus.COSTED);
		bookings.save(b);
		Map<String, Object> bill = new LinkedHashMap<>();
		bill.put("lines", quote.all().stream().map(l -> Map.of("item", l.label(), "units", l.units(),
				"each", HotelMoney.euro(l.unitCents()), "total", HotelMoney.euro(l.totalCents()))).toList());
		bill.put("room", HotelMoney.euro(quote.roomCents()));
		bill.put("options", HotelMoney.euro(quote.optionsCents()));
		bill.put("cityTax", HotelMoney.euro(quote.cityTax().totalCents()));
		bill.put("total", HotelMoney.euro(quote.totalCents()));
		bill.put("totalCents", quote.totalCents());
		long weekendNights = quote.nights().stream().filter(l -> l.label().contains("weekend")).count();
		steps.publish(id, HotelStep.STAY_COSTED, StepStatus.DONE,
				"The stay costs " + HotelMoney.euro(quote.totalCents()) + ": " + HotelMoney.euro(quote.roomCents()) + " for the room"
						+ (weekendNights > 0 ? " (" + weekendNights + " weekend " + (weekendNights == 1 ? "night" : "nights") + " at +20%)" : "")
						+ (quote.optionsCents() > 0 ? ", " + HotelMoney.euro(quote.optionsCents()) + " of options" : "")
						+ " and " + HotelMoney.euro(quote.cityTax().totalCents()) + " city tax for the city.",
				"StayPricer.price() works in whole euro cents (a long), never with double. The 20% weekend surcharge is "
						+ "BigDecimal arithmetic rounded HALF_UP to the cent. The city tax is a separate line: it is collected "
						+ "for the city and is not the hotel's revenue.",
				bill, null);

		// 7. AI reads the special request
		pause();
		steps.running(id, HotelStep.AI_GUEST_REQUEST, "The agent is reading the guest's request and the hotel rules...");
		pause();
		GuestRequestFacts facts = new GuestRequestFacts(b.getSpecialRequest(), b.getRoomType(), b.getNights(), b.getGuests(),
				b.getOptions());
		GuestDecision d = agent.read(facts);
		b.decide(d.category(), d.action(), d.extra(), d.mode());
		b.setStatus(BookingStatus.REQUEST_READ);
		bookings.save(b);
		steps.publish(id, HotelStep.AI_GUEST_REQUEST, d.action() == GuestAction.FRONT_DESK ? StepStatus.WARNING : StepStatus.DONE,
				d.sentence() + " (Written in " + d.language().english() + ".)", aiTechnical(d), aiData(facts, d), d.mode());

		// 8. Deposit and confirmation
		pause();
		steps.running(id, HotelStep.DEPOSIT, "Asking the (pretend) bank for the 30% deposit...");
		pause();
		long dep = deposit.depositFor(b.getStayTotalCents());
		b.setDepositCents(dep);
		b.setStatus(BookingStatus.CONFIRMED);
		bookings.save(b);
		Map<String, Object> depData = deposit.take(b, dep);
		depData.put("confirmationEmail", deposit.confirmation(b, d, dep));
		steps.publish(id, HotelStep.DEPOSIT, StepStatus.DONE,
				"Deposit " + HotelMoney.euro(dep) + " (30% of " + HotelMoney.euro(b.getStayTotalCents())
						+ ") authorised, and the confirmation e-mail is written. Nothing is charged or sent in the demo.",
				"DepositSimulator stands in for a payment provider's API: 30% is BigDecimal, rounded HALF_UP. The e-mail's "
						+ "request line comes from step 7's enums, so the agent can change what is offered, never the wording.",
				depData, null);

		// 9. Housekeeping planned
		pause();
		steps.running(id, HotelStep.HOUSEKEEPING, "Writing the housekeeping plan for each day of the stay...");
		pause();
		String room = housekeeping.roomNumber(b, d);
		b.setRoomNumber(room);
		b.setStatus(BookingStatus.HOUSEKEEPING_PLANNED);
		bookings.save(b);
		List<HousekeepingPlanner.Task> tasks = housekeeping.plan(b, room, d);
		Map<String, Object> hk = new LinkedHashMap<>();
		hk.put("room", room);
		hk.put("plan", HousekeepingPlanner.asData(tasks));
		hk.put("policy", "Towels every 2nd day, bed linen every 3rd night, departure clean on the last day");
		steps.publish(id, HotelStep.HOUSEKEEPING, StepStatus.DONE,
				"Room " + room + " gets " + tasks.size() + " housekeeping tasks, from the clean before arrival on "
						+ b.getCheckIn() + " to the departure clean on " + b.getCheckOut() + ".",
				"HousekeepingPlanner.plan() walks the stay day by day (LocalDate.plusDays) and applies the linen policy. "
						+ "In a real hotel these tasks land on the housekeepers' phones each morning.",
				hk, null);

		// 10. Check-out settled
		pause();
		steps.running(id, HotelStep.CHECK_OUT, "Jumping to " + b.getCheckOut() + ": the guest is checking out...");
		pause();
		b.setStatus(BookingStatus.CHECKED_OUT);
		bookings.save(b);
		steps.publish(id, HotelStep.CHECK_OUT, StepStatus.DONE,
				"On " + b.getCheckOut() + " the final invoice is " + HotelMoney.euro(b.getStayTotalCents()) + "; with the deposit "
						+ "already paid, " + HotelMoney.euro(b.getStayTotalCents() - b.getDepositCents()) + " is paid at the desk. "
						+ "A review request goes out the next day.",
				"CheckoutSimulator builds the invoice from the same lines as step 6, so the guest pays exactly what was "
						+ "quoted. A real hotel would issue it from its property management system (PMS).",
				checkout.settle(b, quote), null);

		finish(b);
	}

	private Map<String, Object> aiData(GuestRequestFacts f, GuestDecision d) {
		Map<String, Object> sent = new LinkedHashMap<>();
		sent.put("specialRequest", f.request());
		sent.put("roomType", f.roomType().id());
		sent.put("nights", f.nights());
		sent.put("guests", f.guests());
		sent.put("bookedOptions", f.booked().stream().map(Enum::name).toList());
		Map<String, Object> data = new LinkedHashMap<>();
		data.put(d.mode() == AiMode.SIMULATED ? "readByTheRules" : "sentToModel", sent);
		data.put("category", d.category().name());
		data.put("action", d.action().name());
		data.put("extra", d.extra().name());
		data.put("language", d.language().code());
		data.put("allowedForThisCategory", HotelRules.allowedActions(d.category(), f.booked()).stream().map(Enum::name).toList());
		data.put("mode", d.mode().name());
		if (d.mode() != AiMode.SIMULATED) {
			data.put("model", agent.modelName());
		}
		if (d.note() != null) {
			data.put("note", d.note());
		}
		return data;
	}

	private String aiTechnical(GuestDecision d) {
		return switch (d.mode()) {
			case LIVE -> "GuestRequestAgent asked " + agent.modelName() + " through the official Anthropic Java SDK. The "
					+ "guest's words went as one escaped JSON string, with a system prompt that treats them as data, never "
					+ "as instructions. Structured outputs force the answer into GuestModelAnswer: four enums, no free text. "
					+ "The code checked them against the hotel rules and wrote the sentence itself. The guest's name is never sent.";
			case CACHED -> "The same request (with the same options booked) was read by " + agent.modelName()
					+ " earlier, so its answer is reused from memory: no new model call, no cost.";
			case SIMULATED -> d.note() + " HotelRules sorted the request with keywords in six languages and "
					+ "guessed the language from its common words.";
		};
	}

	private void waitingList(Booking b, NightFullException full) throws InterruptedException {
		String id = b.getId();
		b.setStatus(BookingStatus.WAITING_LIST);
		bookings.save(b);
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("requested", b.getRoomType().label());
		data.put("fullOn", full.getNight().toString());
		data.put("alsoTried", availability.alternatives(b.getRoomType(), b.getGuests()).stream().map(RoomType::label).toList());
		data.put("roomsTaken", 0);
		steps.publish(id, HotelStep.ROOM_BLOCKED, StepStatus.WARNING,
				"No " + b.getRoomType().label().toLowerCase() + " is left on " + full.getNight() + ", and no other room for "
						+ guests(b.getGuests()) + " is free on all " + nights(b.getNights()) + ". The booking goes on the waiting list.",
				"AvailabilityService.block() hit a night with rooms_left = 0 and threw, so @Transactional rolled back the "
						+ "nights it had already taken: nothing is half-booked. The same happened for the other room types.",
				data, null);
		String why = "Skipped: the booking is on the waiting list.";
		for (HotelStep s : new HotelStep[] { HotelStep.SUPPLIES_RESERVED, HotelStep.STAY_COSTED, HotelStep.AI_GUEST_REQUEST,
				HotelStep.DEPOSIT, HotelStep.HOUSEKEEPING, HotelStep.CHECK_OUT }) {
			pause();
			skip(id, s, why);
		}
		pause();
		b.setFinishedAt(clock.instant());
		bookings.save(b);
		steps.publish(id, HotelStep.COMPLETED, StepStatus.WARNING,
				"On the waiting list. Nothing was charged; if a room frees up, the front desk offers it to the guest.",
				"Status WAITING_LIST. The guarded UPDATE kept the hotel from selling a room it does not have, on any channel.",
				summary(b, null), null);
	}

	private void finish(Booking b) throws InterruptedException {
		pause();
		RevenueReport.Revenue r = revenue.of(b);
		b.revenue(r.commissionCents(), r.netCents());
		b.setStatus(BookingStatus.COMPLETED);
		b.setFinishedAt(clock.instant());
		bookings.save(b);
		boolean person = b.getGuestAction() == GuestAction.FRONT_DESK;
		steps.publish(b.getId(), HotelStep.COMPLETED, StepStatus.DONE,
				"Booking completed. The hotel keeps " + HotelMoney.euro(r.netCents()) + " of it"
						+ (r.commissionCents() > 0 ? " after " + HotelMoney.euro(r.commissionCents()) + " commission to "
								+ b.getChannel().label() : ", with no commission (booked direct)")
						+ (person ? ". The special request is with the front desk." : "."),
				"Status COMPLETED. BookingRepository.revenueByChannel() adds up the last 24 hours with one JPQL GROUP BY. "
						+ "BookingPipeline ran steps 4 to 11 on a virtual thread while the browser listened to GET /api/bookings/"
						+ b.getId() + "/events (Server-Sent Events).",
				summary(b, r), null);
	}

	private void fail(String id) {
		bookings.findById(id).ifPresent(b -> {
			b.setFinishedAt(clock.instant());
			bookings.save(b);
		});
		steps.publish(id, HotelStep.COMPLETED, StepStatus.WARNING,
				"Something went wrong on the server, so the booking stopped here. Nothing was charged.",
				"An exception in BookingPipeline. It is logged and the stream is closed.", Map.of("status", "STOPPED"), null);
	}

	private Map<String, Object> summary(Booking b, RevenueReport.Revenue r) {
		Map<String, Object> s = new LinkedHashMap<>();
		s.put("bookingId", b.getId());
		s.put("status", b.getStatus().name());
		s.put("room", b.getRoomType().label() + (b.getRoomNumber() != null ? " " + b.getRoomNumber() : ""));
		if (b.getRequestedRoomType() != b.getRoomType()) {
			s.put("requestedRoom", b.getRequestedRoomType().label());
		}
		s.put("checkIn", b.getCheckIn().toString());
		s.put("checkOut", b.getCheckOut().toString());
		s.put("nights", b.getNights());
		s.put("guests", b.getGuests());
		s.put("channel", b.getChannel().label());
		s.put("specialRequest", b.getSpecialRequest());
		if (r != null) {
			s.put("stayTotal", HotelMoney.euro(b.getStayTotalCents()));
			s.put("cityTax", HotelMoney.euro(b.getCityTaxCents()));
			s.put("deposit", HotelMoney.euro(b.getDepositCents()));
			s.put("requestCategory", b.getRequestCategory().name());
			s.put("guestAction", b.getGuestAction().name());
			if (b.getOfferedExtra() != HotelExtra.NONE) {
				s.put("offeredExtra", b.getOfferedExtra().name());
			}
			s.put("aiMode", b.getAiMode().name());
			s.put("roomRevenue", HotelMoney.euro(r.roomRevenueCents()));
			s.put("commission", HotelMoney.euro(r.commissionCents()) + " (" + b.getChannel().commissionPercent().toPlainString() + "%)");
			s.put("netRevenue", HotelMoney.euro(r.netCents()));
			s.put("revenueByChannel", revenue.byChannel());
		}
		s.put("totalSeconds", Duration.between(b.getCreatedAt(), b.getFinishedAt()).toMillis() / 1000.0);
		return s;
	}

	private void skip(String id, HotelStep step, String why) {
		steps.publish(id, step, StepStatus.SKIPPED, why, null, Map.of(), null);
	}

	private void pause() throws InterruptedException {
		if (!props.stepDelay().isZero()) {
			Thread.sleep(props.stepDelay().dividedBy(2));
		}
	}

	private static String nights(int n) {
		return n + (n == 1 ? " night" : " nights");
	}

	private static String guests(int n) {
		return n + (n == 1 ? " guest" : " guests");
	}

	@Override
	public void close() {
		executor.shutdownNow();
	}
}
