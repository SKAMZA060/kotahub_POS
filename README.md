# Kotahub

Kotahub is a Java desktop point-of-sale terminal for SpazaHub. Hub is authoritative for
licence access, shop profile, the product catalogue, and completed sales. The desktop
application retains the till/cart interaction and does not expose the legacy
administration and management screens.

## Build and run

Requires Java 17 and Maven:

```sh
mvn clean package
java -jar target/kotahub-1.0.0.jar
```

The client uses the Hub API base URL configured by `KOTAHUB_HUB_BASE_URL` or the Java
system property `kotahub.hub.baseUrl`. The property takes precedence. For example:

```sh
KOTAHUB_HUB_BASE_URL=https://hub.example.test java -jar target/kotahub-1.0.0.jar
java -Dkotahub.hub.baseUrl=https://hub.example.test -jar target/kotahub-1.0.0.jar
```

When neither is provided, the development default is `http://localhost:8080`. HTTPS is
required for public Hub hosts. For a private/LAN development Hub using plain HTTP, opt
in explicitly with `KOTAHUB_ALLOW_INSECURE=true` or
`-Dkotahub.allowInsecure=true`; Kotahub does not allow credentials or sales to be sent
to a public HTTP host. Kotahub does not use a local database; shop, catalogue, licence,
and sale data come from Hub.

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
- Card checkout is disabled in this first integration. Hub's shared payment endpoints
  expose capabilities and provider intents, but the client has not implemented the
  provider-specific QR/redirect/confirmation workflow. The former Enter-to-confirm
  dialog was only a local simulation and is not used to create Hub sales.
- Recent till activity is session-only. The client contains no local database, DAO,
  Kafka, or management-screen implementation.
