# AI order flow demo: the galaxy projector shop

A pretend online shop with two products. Place an order and watch a **Java 21 / Spring Boot** backend run it through
**11 steps**, live, with every step explained twice: in one plain sentence and in technical detail (class, method,
SQL, HTTP, JSON). Step 5 is an **AI agent**: a Claude model (Claude Haiku 5.5, through the official Anthropic Java
SDK) decides what to do with the order, inside rules the code enforces.

> **This is a demo.** Nothing is sold, nothing is paid, the stock is made up, and no e-mail is sent. It is an
> illustration written for learning, not a client's system.

## Three demos in one app

The same Spring Boot app runs three demos. Each one has 11 steps, one AI step and its own page:

| Page | Demo | AI step | Read more |
|---|---|---|---|
| `/` | The galaxy projector shop: an order, stock, invoice, courier | 5: decides what to do with the order | this file |
| `/logistics/` | Project Meridian: a parcel abroad from a 3PL warehouse (FEFO batches, the destination's VAT and currency), then a return | 10: the returns agent reads the customer's message | [docs/logistics.md](docs/logistics.md) |
| `/hotel/` | Project Fjord: a 40-room hotel; the room is blocked on every channel, supplies are reserved per night, city tax is added | 7: the guest agent reads the special request | [docs/hotel.md](docs/hotel.md) |

They share the plumbing in `eu.medusastudio.demo.core` (the step stream, the AI budget, the try limits) and the page
engine in `static/shared/demo-kit.js`. Add `?embed=1` to any page to show it without its header inside an iframe.

## Run it in 5 minutes

Get the code: [download the ZIP](https://github.com/saftamaria/ai-order-flow-demo/archive/refs/heads/main.zip) (no GitHub
account needed) or `git clone https://github.com/saftamaria/ai-order-flow-demo.git`.

You need **Java 21** (for example [Eclipse Temurin](https://adoptium.net)). Maven comes with the project (`mvnw`).

```bash
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

Open <http://localhost:8080>, choose a product, and place an order. Run the tests with `./mvnw test` (they never
call a real model).

The AI step is **off by default**: step 5 then uses the fixed shop rules, nothing leaves your computer and it costs
nothing. To let a real model decide:

```bash
ant auth login                  # or set ANTHROPIC_API_KEY
DEMO_AI_ENABLED=true ./mvnw spring-boot:run
```

On Windows PowerShell: `$env:DEMO_AI_ENABLED="true"; .\mvnw.cmd spring-boot:run`.

The database is H2, in memory: it starts with 7 star projectors and 40 slide packs, and everything is gone when you stop the app.

## The 11 steps

| # | Step | Class | What to look at |
|---|---|---|---|
| 1 | Order received | [`OrderController`](src/main/java/eu/medusastudio/demo/shop/web/OrderController.java) | `@PostMapping`, `@RequestBody`, 201 Created with a `Location` header |
| 2 | Validated | [`OrderRequest`](src/main/java/eu/medusastudio/demo/shop/web/OrderRequest.java), [`OrderValidator`](src/main/java/eu/medusastudio/demo/shop/steps/OrderValidator.java) | Bean Validation annotations, HTTP 400 with field messages |
| 3 | Saved | [`OrderRepository`](src/main/java/eu/medusastudio/demo/shop/repository/OrderRepository.java) | Spring Data JPA: an interface, no implementation |
| 4 | Stock check | [`StockService.check()`](src/main/java/eu/medusastudio/demo/shop/steps/StockService.java) | read-only transaction |
| 5 | AI agent decision | [`AiDecisionAgent`](src/main/java/eu/medusastudio/demo/shop/steps/AiDecisionAgent.java), [`ClaudeDecisionModel`](src/main/java/eu/medusastudio/demo/shop/ai/ClaudeDecisionModel.java) | one Messages API call with structured outputs, and the guard around it |
| 6 | Simulated payment | [`PaymentSimulator`](src/main/java/eu/medusastudio/demo/shop/steps/PaymentSimulator.java) | money in cents, never `double` |
| 7 | Stock reserved | [`StockService.reserve()`](src/main/java/eu/medusastudio/demo/shop/steps/StockService.java), [`ProductRepository.take()`](src/main/java/eu/medusastudio/demo/shop/repository/ProductRepository.java) | `@Transactional`, an `UPDATE ... WHERE quantity >= n` guard |
| 8 | Warehouse | [`FulfilmentService`](src/main/java/eu/medusastudio/demo/shop/steps/FulfilmentService.java) | the picking list |
| 9 | Shipping | [`ShippingSimulator`](src/main/java/eu/medusastudio/demo/shop/steps/ShippingSimulator.java) | an injected `Clock`, working days |
| 10 | Customer notified | [`NotificationSimulator`](src/main/java/eu/medusastudio/demo/shop/steps/NotificationSimulator.java) | the message, not sent |
| 11 | Completed | [`OrderPipeline`](src/main/java/eu/medusastudio/demo/shop/OrderPipeline.java) | steps 4-11 on a virtual thread |

Steps 1-3 run while the browser waits for the answer to `POST /api/orders`. Steps 4-11 run in the background, and
each one is pushed to the browser with **Server-Sent Events** by [`EventHub`](src/main/java/eu/medusastudio/demo/core/pipeline/EventHub.java).

### Step 5: the AI agent

The model may choose one of five decisions:

| Decision | What happens next |
|---|---|
| `APPROVE` | the usual path |
| `SUGGEST_BUNDLE` | approved, with the other product suggested |
| `SPLIT_SHIPMENT` | what is on the shelf ships now, the rest after the restock |
| `BACKORDER` | nothing is packed or shipped yet |
| `MANUAL_REVIEW` | steps 6-10 are skipped, the order waits for a person |

How [`AiDecisionAgent`](src/main/java/eu/medusastudio/demo/shop/steps/AiDecisionAgent.java) keeps the model useful,
cheap and safe:

1. **The code decides what is possible.** [`ShopRules.allowed()`](src/main/java/eu/medusastudio/demo/shop/ai/ShopRules.java)
   works out the decisions that fit the stock (an empty shelf can never be `APPROVE`), and the model is told to pick
   one of those.
2. **Only facts, no personal data.** The model gets the product id, quantity and stock as JSON. The customer's name
   never leaves the server, so there is also no free text a visitor could use to steer the model.
3. **Strict JSON.** [`ClaudeDecisionModel`](src/main/java/eu/medusastudio/demo/shop/ai/ClaudeDecisionModel.java) asks for
   structured output matching the [`ModelAnswer`](src/main/java/eu/medusastudio/demo/shop/ai/ModelAnswer.java) record,
   so there is nothing to parse by hand.
4. **A guard on the answer.** A decision outside the allowed list, or an empty reason, is thrown away and the fixed
   rules decide instead.
5. **A cache.** The same situation (product, quantity, stock) reuses the earlier answer: mode `CACHED`, no new call.
6. **A daily budget.** At most `DEMO_AI_DAILY_CAP` real calls per day for the whole demo; above that, fixed rules.
7. **Never a single point of failure.** Timeout, overload, rate limit, refusal, no credentials: the order still gets a
   decision from the fixed rules.

Every event says which way step 5 went: `"aiMode": "LIVE"` (the model decided now), `"CACHED"` or `"SIMULATED"`
(fixed rules, with a `note` saying why).

## The API

| Method | Path | Answers |
|---|---|---|
| GET | `/api/health` | 200 |
| GET | `/api/products` | 200, products and stock |
| GET | `/api/limits/me` | 200, `{ "remaining": 2, "max": 2, "windowHours": 24 }` |
| POST | `/api/orders` | 201 `{ "orderId": "DEMO-1001", "remaining": 1 }` · 400 invalid · 429 no tries left |
| GET | `/api/orders/{id}` | 200, the order and its steps · 404 |
| GET | `/api/orders/{id}/events` | `text/event-stream`, one `step` event per change |
| GET | `/api/admin/stats` | 200 with header `X-Admin-Key` · 401 · 404 while no key is set |

```bash
curl -i -X POST localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{ "productId": "star-projector", "quantity": 3, "customerName": "Jo Demo" }'

curl -N localhost:8080/api/orders/DEMO-1001/events
```

## Limits and privacy

- **2 tries per demo per visitor in 24 hours** (orders, shipments and bookings count separately). A visitor is an IP address. [`LimitInterceptor`](src/main/java/eu/medusastudio/demo/core/ratelimit/LimitInterceptor.java)
  answers 429 before the request body is even read; an invalid order costs no try.
- **No IP addresses are stored**, only an HMAC-SHA256 fingerprint ([`TryLimiter`](src/main/java/eu/medusastudio/demo/core/ratelimit/TryLimiter.java)),
  deleted after 24 hours together with the orders.
- Behind a proxy, the address comes from `X-Forwarded-For`, counted **from the end** by the number of trusted proxies
  ([`ClientIpResolver`](src/main/java/eu/medusastudio/demo/core/ratelimit/ClientIpResolver.java)), so a visitor cannot get new tries by sending the header themselves.
- The stock refills every hour.

## Settings

In [`application.properties`](src/main/resources/application.properties), prefix `demo.`. Secrets come from
environment variables (see [`.env.example`](.env.example)); never write them into the file.

| Variable | Meaning |
|---|---|
| `DEMO_IP_HASH_SECRET` | key for the IP fingerprints; empty = random at every start |
| `DEMO_ADMIN_KEY` | key for `/api/admin/stats`; empty = endpoint off |
| `DEMO_TRUSTED_PROXY_HOPS` | `0` locally, `3` on Render |
| `DEMO_CLIENT_IP_HEADER` | empty locally, `CF-Connecting-IP` on Render (Cloudflare writes the visitor's address there) |
| `DEMO_AI_ENABLED` | `true` = step 5 asks the model; `false` (default) = fixed rules only |
| `ANTHROPIC_API_KEY` | the key for the model (on your computer, `ant auth login` works instead) |
| `DEMO_AI_DAILY_CAP` | real model calls per day for the whole demo; 50 by default |
| `PORT` | set by the host; 8080 by default |

## Deploy on Render

[![Deploy to Render](https://render.com/images/deploy-to-render-button.svg)](https://render.com/deploy?repo=https://github.com/saftamaria/ai-order-flow-demo)

Render runs Java through Docker. The button (or **New → Blueprint** on your own fork) reads [`render.yaml`](render.yaml):
a free web service built from the [`Dockerfile`](Dockerfile), with the `DEMO_` settings filled in. Render makes the
two secrets itself and asks you for `ANTHROPIC_API_KEY`; leave it empty and step 5 uses the fixed rules. Set a monthly
spend limit in the Anthropic Console as well: the daily cap protects the budget, the Console limit is the last net.
The free plan sleeps after 15 quiet minutes; the page shows "Waking up the demo server" and retries `/api/health`
until it answers.

To put the page on another website, copy the three files from `src/main/resources/static`, add the server address to
`demo.allowed-origins`, and before `app.js` set:

```html
<script>window.DEMO_CONFIG = { api: 'https://your-demo.onrender.com' };</script>
```

## Exercises

1. Add a third product. Which files do you need to touch? (Hint: only one.)
2. Make orders of 6 projectors or more go to review instead of 8. Change the test first.
3. Add a step "Invoice" between 6 and 7. What has to change in `OrderStep`, the pipeline and the page?
4. Replace H2 with PostgreSQL. Which settings change, and which code does not?
5. Two people order the last projector at the same second. Read `ProductRepository.take()` and explain why only one gets it.
6. Change the shop rules in the system prompt of `ClaudeDecisionModel` (for example: suggest the projector with large slide-pack
   orders). Which test in `AiDecisionAgentTest` shows that the guard still holds?

## License

[MIT](LICENSE). The product photos in `src/main/resources/static/img` were generated with AI for this demo; they show
no real product or brand.

