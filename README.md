# Kotahub

Kotahub is a Java desktop point-of-sale terminal for SpazaHub. Hub is authoritative for
licence access, shop profile, the product catalogue, and completed sales. The desktop
application retains the till/cart interaction and does not expose the legacy
administration and management screens.

## Build and run

Requires Java 25 (LTS) and Maven:

```sh
mvn clean package
java -jar target/kotahub-1.0.0.jar
```

The client uses the Hub API base URL configured by `KOTAHUB_HUB_BASE_URL` or the Java
system property `kotahub.hub.baseUrl`. The property takes precedence. The default is the
production Hub origin, `https://myspazapos.co.za`; configure an override for development or
staging. For example:

```sh
KOTAHUB_HUB_BASE_URL=https://hub.example.test java -jar target/kotahub-1.0.0.jar
java -Dkotahub.hub.baseUrl=https://hub.example.test -jar target/kotahub-1.0.0.jar
```

HTTPS is required for public Hub hosts. For a private/LAN development Hub using plain HTTP, opt
in explicitly with `KOTAHUB_ALLOW_INSECURE=true` or
`-Dkotahub.allowInsecure=true`; Kotahub does not allow credentials or sales to be sent
to a public HTTP host. Kotahub does not use a local database; shop, catalogue, licence,
sale, and cleared-order state come from Hub.

## Starting a till

An active internet connection and a valid Hub licence are required to open a terminal
session. Kotahub verifies the key online, exchanges it for the existing desktop token,
loads the authenticated shop profile, and then opens the POS. A failed or offline
verification does not open the terminal.

Products are read from Hub's desktop catalogue. The last successful catalogue is cached
under `~/.kotahub/cache/products.json` so the current session can continue to display
its products during a temporary connection loss. A saved catalogue does not bypass the
online licence gate.

Cash sales are submitted to `POST /api/desktop/sales` using Hub's existing
`SaleRequestDTO` contract. The client-generated `requestId` is retained across retries
and Hub treats that key idempotently. If the connection or Hub has a retryable failure,
the request is saved in `~/.kotahub/outbox/sales.json` and retried periodically while
the terminal remains open. The cart is cleared only after Hub accepts the sale or the
outbox durably stores it; an outbox write failure leaves the cart available for retry.
Queued sales are identified as pending sync and are not represented as Hub-completed
sales until the server accepts them.

## Existing Hub API contract used

- `POST /api/desktop/license/verify`
- `POST /api/desktop/auth/token`
- `GET /api/desktop/shop`
- `GET /api/desktop/products?refresh=true`
- `GET /api/desktop/products/barcode/{barcode}` (available through the API adapter)
- `POST /api/desktop/sales`
- `GET /api/desktop/sales/open`
- `GET /api/desktop/sales/recent`
- `POST /api/desktop/sales/{saleId}/clear`
- `GET /api/desktop/payments/capabilities`
- `POST /api/desktop/payments/intents`
- `GET /api/desktop/payments/intents/{intentId}`
- `POST /api/desktop/payments/intents/{intentId}/cancel`
- `POST /api/desktop/payments/intents/{intentId}/confirm-manual`

The current Hub `ProductDTO` has no image URL. Kotahub's catalogue adapter and product
model accept a nullable `imageUrl`, and the image provider will asynchronously cache
valid image URLs when Hub adds that property. Until then, the existing generic product
image is used.

## Known contract and behavior limits

- The sale request contract does not include the till's customer name, local order time,
  or a terminal identifier. Kotahub therefore does not invent or send those fields;
  customer names remain local to the receipt/active screen.
- Hub verifies stock and calculates the final sale total when a queued request syncs.
  Stock can change while a terminal is offline, so Hub may reject an eventual replay.
  Such requests are retained in the outbox for operator follow-up and are not discarded.
- When a gateway is configured and available, the till asks Hub for payment capabilities,
  records the sale first, then creates a provider payment intent from that Hub sale and shows
  the returned payment code/link. The amount is taken from Hub's recorded sale, not trusted
  from the till. Unconfirmed or failed payments remain recorded as unpaid and are not printed
  as paid receipts. Cash and other manually taken payments continue to use the normal sale flow.
- Printed receipts carry two different QR payloads when applicable: the payment QR is returned
  by Hub and is for the customer to pay; the `KOTAHUB-ORDER:` code is for staff to clear the
  completed order at the till. Scanning a payment URL cannot clear an order.
- Orders are reloaded from Hub's open-order list on startup. A cashier can clear one from the
  order panel or scan its order QR; Kotahub removes it locally only after Hub confirms the
  owner-scoped clear. Clearing hides the order from the active till list but retains the sale
  in Hub history and reporting.
- The client contains no local database, DAO, Kafka, or management-screen implementation.
