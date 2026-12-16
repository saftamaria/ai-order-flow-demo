# The hotel demo (Project Fjord)

A booking at a fictional 40-room hotel, processed by the same Spring Boot app as the shop. Open it at `/hotel/`.
The Fjord demo hotel does not exist: nothing is booked, nothing is paid, nothing is sent.

You pick a room, the nights, the guests, a few options and where the booking comes from (the hotel's website,
Booking.com or Expedia). You also write a **special request in any language**. Eleven steps then run on the server,
and the page explains each one twice: in plain words, and in Java terms. Step 7 is where an AI agent reads the request.

## The 11 steps

| # | Step | Class | What to look at |
|---|------|-------|-----------------|
| 1 | Booking received | `BookingController.create()` | A JSON body read into the record `BookingRequest` |
| 2 | Validated | `BookingValidator.validate()` | Bean Validation, then checks that need the hotel's data. A mistake costs no try |
| 3 | Saved | `BookingRepository.save()` | Spring Data JPA writes `INSERT INTO bookings` |
| 4 | Room blocked on every channel | `AvailabilityService.block()` | One guarded `UPDATE ... WHERE rooms_left >= 1` per night, all in one `@Transactional`: a stay is held whole or not at all. A full room type is swapped for one that fits; if none fits, the booking goes on the waiting list |
| 5 | Supplies set aside | `SupplyService.reserve()` | House standards (towels every 2nd night, linen every 3rd) turned into numbers, and a refill request below a threshold |
| 6 | Stay costed | `StayPricer.price()` | Money as `long` cents; the weekend surcharge with `BigDecimal` and `HALF_UP`; the city tax kept apart |
| 7 | AI reads the special request | `GuestRequestAgent.read()` | See below |
| 8 | Deposit and confirmation | `DepositSimulator.take()` | 30% deposit (simulated) and the confirmation e-mail, written but not sent |
| 9 | Housekeeping planned | `HousekeepingPlanner.plan()` | A task list per day of the stay, with `LocalDate.plusDays()` |
| 10 | Check-out settled | `CheckoutSimulator.settle()` | The invoice reuses the quote of step 6 |
| 11 | Revenue by channel | `BookingPipeline.finish()` | Commission per channel, and a JPQL `GROUP BY` over the last 24 hours |

Steps 1 to 3 run while the browser waits for the answer to `POST /api/bookings`. Steps 4 to 11 run on a virtual thread,
and every step is pushed to the page with Server-Sent Events.

## How the AI step is kept safe

The shop's AI step gets only numbers. The hotel's AI step is different: the guest's request is free text typed by a
member of the public, and it does go to the model. So:

- **The text is data, not instructions.** It is cut to 300 characters, cleaned of control characters, and sent as one
  escaped JSON string. The system prompt says that whatever it says, it is a guest's words and never an order.
- **The answer is four enums, nothing else.** Structured outputs force it into `GuestModelAnswer`: a category, an
  action (`HANDLE_AUTOMATICALLY`, `OFFER_EXTRA`, `FRONT_DESK`), an extra from the hotel's list, and a language code.
  There is no text field, so a visitor cannot make the page show anything the code did not write.
- **The code writes every sentence.** `HotelRules.sentence()` builds the text on the page, and the e-mail line, from the enums.
- **A guard checks the answer** (`GuestRequestAgent.check()`): the action must be allowed for that kind of request, an
  offered extra must be on offer and not already booked. Allergies and diets, accessibility and complaints can only go
  to `FRONT_DESK`: health and safety are never automated.
- **A safety net that does not trust the model.** If the keyword rules see an allergy, accessibility or a complaint in
  the text, only `FRONT_DESK` is accepted, even if the model was talked into calling it something else.
- **No personal data.** The guest's name never leaves the server.
- **The model is never a single point of failure.** Switched off, over the daily budget (shared with the shop), no
  answer, or an answer that breaks a rule: the fixed rules decide (mode `SIMULATED`), with keywords in English,
  German, French, Italian, Spanish and Romanian and a simple language guess. The same request is answered from memory
  the second time (mode `CACHED`).

## Endpoints

| Method | Path | What |
|--------|------|------|
| `GET` | `/api/hotel/catalog` | Rooms and prices, options, channels, city tax, and the rooms left for the next four weeks |
| `POST` | `/api/bookings` | A new booking. `201` with `{bookingId, remaining}`, `400` with `{"error": "invalid_order", "fields": {...}}`, `429` when both tries are used |
| `GET` | `/api/bookings/{id}` | The booking and all its steps so far |
| `GET` | `/api/bookings/{id}/events` | The steps live (`text/event-stream`) |
| `GET` | `/api/limits/me?demo=hotel` | Tries left. The hotel counts its own 2 tries per 24 hours, apart from the shop and the logistics demo |

Example:

```json
{ "roomType": "double", "checkIn": "2027-01-18", "nights": 3, "guests": 2, "options": ["breakfast"],
  "channel": "booking", "guestName": "Jo Demo",
  "specialRequest": "Wir feiern unseren Hochzeitstag. Ist eine kleine Überraschung möglich?" }
```

## Things to try

- The German anniversary: a celebration, so a cake is offered in the confirmation e-mail.
- The French nut allergy: always over to the front desk, and the booking still completes.
- A night marked "full" in the calendar: the room type is swapped for one that fits, or the booking goes on the waiting list.
- Booking.com or Expedia against the hotel website: compare what the hotel keeps in step 11.

## The code

Everything is in `eu.medusastudio.demo.hotel`: `catalog` (rooms, options, channels, money), `model` and `repository`
(the tables `bookings`, `room_nights`, `hotel_supplies`), `steps` (one class per step), `ai` (the model, the rules and
the guard) and `web` (the controllers). The page is `src/main/resources/static/hotel/`, built on the shared
`static/shared/demo-kit.js`. The tests are in `src/test/java/eu/medusastudio/demo/hotel/`.
