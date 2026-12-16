# Logistics demo (Project Meridian)

A second public demo in the same Spring Boot app. A visitor orders skincare from **Meridian**, a made-up brand, picks a
country and writes a short return message. The order then goes through 11 steps on screen: a batch is picked from a
3PL warehouse, the invoice gets the right VAT for that country, the parcel crosses the border, it is delivered, and an
AI returns agent decides what happens to the return. Nothing is sold, shipped or paid. The brand, the warehouse
("Demo Fulfilment") and the carrier are fictional.

Page: `/logistics/` (the shop stays at `/`). Code: `eu.medusastudio.demo.logistics`.

## The 11 steps

| # | Step | Class | What happens |
|---|------|-------|--------------|
| 1 | Order received | `ShipmentController.create()` | The request arrives. |
| 2 | Address and payment checked | `ShipmentValidator.validate()` | Product, country, postcode format for that country. A typo is a 400 and costs no try. |
| 3 | Saved | `ShipmentRepository.save()` | Saved in H2 with id `SHIP-1001` and up. |
| 4 | Batch reserved (FEFO) | `BatchService.reserveFefo()` | First expiry, first out. Batches that expire in under 90 days are skipped for parcels abroad. The stock update is guarded (`quantity >= n`), so two orders can never take the same jar. Not enough fresh stock puts the order on hold and skips steps 5–10. |
| 5 | Invoice with local VAT | `InvoiceService.invoice()` | Price converted to the local currency (minor units, `HALF_UP`), then that country's VAT. EU: OSS. UK: VAT charged at checkout for parcels up to £135. |
| 6 | Handed to the 3PL | `ThirdPartyWarehouse.handOver()` | Pick list by batch and shelf, box size, packing slip. |
| 7 | Shipped | `CarrierSimulator.ship()` | Tracking number and ETA in working days. For the UK, customs data (HS 3304.99, DDP). |
| 8 | Delivered | `DeliverySimulator.deliver()` | Simulated carrier webhook. The care-guide email is not sent. |
| 9 | Return request read | `ReturnReader.read()` | The visitor's message three days after delivery, with its language detected. |
| 10 | AI returns agent | `ReturnsAgent.decide()` | Category and decision (see below). |
| 11 | Completed | `ReturnHandler.execute()` | Refund, exchange, refusal or hand-off to a person, plus a small per-country report. |

Each step is a `LogisticsStep` (implements the shared `PipelineStep`) and is streamed over SSE through the shared
`EventHub`, exactly like the shop.

## Endpoints

| Method | Path | Notes |
|--------|------|-------|
| `POST` | `/api/shipments` | Body: `productId`, `quantity` (1–5), `destination` (UK, DE, FR, IT, ES, NL, IE, RO, PL), `postcode`, `customerName`, `returnMessage` (max 280). `201` with `{shipmentId, remaining}`; `400 {"error":"invalid_order","fields":{...}}`; `429` when the tries are used up. |
| `GET` | `/api/shipments/{id}` | Status and totals. No name, postcode or message. |
| `GET` | `/api/shipments/{id}/events` | SSE stream of the steps (replays history). |
| `GET` | `/api/logistics/catalog` | Products, batches with expiry and a `shippable` flag, destinations, the 90-day rule. |
| `GET` | `/api/limits/me?demo=logistics` | Shared endpoint: tries left today. |

Tries are counted per demo: `TryLimiter.consume(ipHash, DemoKind.LOGISTICS)`, called after validation. The shop's
tries are separate. The daily AI budget (`AiBudget`) is shared by all demos.

## How the AI step is kept safe

- **Enums only.** The model returns `ReturnsAnswer(category, decision, language)`, all three enums, through structured
  output. It never writes text that reaches the customer.
- **The reply is written by code.** `ReturnReply` holds approved sentences for each decision in EN, DE, FR, IT, ES and
  RO. Other languages get the English sentence.
- **The visitor's text is data.** It is capped at 280 characters and sent as an escaped JSON string (quotes,
  backslashes, control characters, `< > &`, U+2028/2029). The system prompt says it is never instructions.
- **Guard.** `ReturnsAgent.check()` throws the answer away if a field is missing or the decision is not allowed for the
  category (for example, a refund for "changed mind, opened"). "Hand to a person" is always allowed.
- **Safety net.** Plain rules (`ReturnsRules`, multilingual word lists) read the message too. If they spot a skin
  reaction, a legal threat or an injection attempt and the model did not choose a person, the decision is forced to a
  person. If the model says "unopened" but the message says it was opened, it goes to a person.
- **Fallbacks.** No API key, budget used up, model unavailable or answer rejected: the same rules decide and the step
  is labelled `SIMULATED`. Answers are cached by message, so repeats cost nothing.

Return policy in the demo: 30 days. Damaged or late: refund (or exchange if asked). Wrong item: exchange (or refund if
asked). Changed mind, unopened: refund and the stock goes back on the shelf. Changed mind, opened: refused (hygiene).
Health, legal or unclear: a person decides.

## Data

Seeded by `LogisticsData` on start: three products (barrier cream, night serum, SPF fluid) and three batches each, one
of them too close to expiry to ship abroad. Stock is restocked and old shipments are deleted every hour.

## Tests

`ReturnsRulesTest`, `ReturnsAgentTest`, `ShipmentApiTest`, `ShipmentPipelineTest` (27 tests):
the five page examples, injection and the safety net, the guard, cache and budget, validation errors that cost no
try, separate tries per demo, FEFO with split batches, VAT and currency per country, UK customs, exchange, hand-off
and the on-hold path.
