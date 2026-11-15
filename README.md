# Kotahub

Kotahub is a Java desktop point-of-sale terminal for MySpazaPOS. Hub is authoritative for
licence access, shop profile, the product catalogue, and completed sales. The desktop
application retains the till/cart interaction and does not expose the legacy
administration and management screens.

## Build and run

Requires Java 25 (LTS) and Maven:

```sh
mvn clean package
java -jar target/kotahub-1.0.0.jar
```

The Hub origin is resolved in this order, first match wins:

1. the Java system property `kotahub.hub.baseUrl`
2. the `KOTAHUB_HUB_BASE_URL` environment variable
3. `kotahub.hub.baseUrl` in the config file `~/.kotahub/hub.properties`
4. the production Hub, `https://myspazapos.co.za`

The licence screen shows the Hub URL currently in use, so a terminal pointed at the wrong Hub is
visible before a key is typed. To test against the Hub running on your own machine:

```sh
# one launch, no files touched; picks a Java 25 runtime even if `java` on PATH is older
./run-local.sh
# equivalent, if you prefer the jar directly
java -Dkotahub.hub.baseUrl=http://127.0.0.1:8081 -jar target/kotahub-1.0.0.jar
```

The first line of the terminal window reports the endpoint in use, for example
`Kotahub Hub endpoint: http://127.0.0.1:8081`.

To make that the default for this machine, write the config file once:

```sh
mkdir -p ~/.kotahub
printf 'kotahub.hub.baseUrl=http://127.0.0.1:8081\n' > ~/.kotahub/hub.properties
```

The property and the environment variable still override the file, so a single staging run needs
no edit. Point at a different file with `-Dkotahub.config=/path/to/hub.properties`.

```sh
KOTAHUB_HUB_BASE_URL=https://hub.example.test java -jar target/kotahub-1.0.0.jar
java -Dkotahub.hub.baseUrl=https://hub.example.test -jar target/kotahub-1.0.0.jar
```

HTTPS is required for public Hub hosts. For a private/LAN development Hub using plain HTTP, opt
in explicitly with `KOTAHUB_ALLOW_INSECURE=true` or
`-Dkotahub.allowInsecure=true`; Kotahub does not allow credentials or sales to be sent
to a public HTTP host. Kotahub does not use a local database; shop, catalogue, licence,
sale, and cleared-order state come from Hub.

## Building an installer

```sh
./package.sh
```

Produces a native installer for the machine it runs on:

| OS | Artifact | Notes |
|---|---|---|
| Ubuntu / Debian | `dist/kotahub_<version>_amd64.deb` | Installs to `/opt/kotahub` with a menu entry |
| Windows 10/11 | `dist/kotahub_<version>_win64.msi` | Needs WiX Toolset 3.x on `PATH` |

Both bundle their own Java 25 runtime, so a shop does not have to install Java to run the till.
jpackage cannot cross-build: run the script on each target OS (or in a matching CI runner).

## Releasing

CI does this, not a server. A push to `main`/`master` builds both installers on GitHub runners and
publishes them to the download bucket — no VM, no manual upload.

| Trigger | Builds | Uploads to S3 | GitHub Release |
|---|---|---|---|
| push to `main`/`master` | yes | yes (replaces the download) | no |
| push tag `v1.2.0` | yes | yes | yes, as a **draft** |
| manual run | yes | yes | only if "publish release" is ticked |

Two keys are written per platform:

| Key | Purpose |
|---|---|
| `kotahub_amd64.deb` / `kotahub_win64.msi` | what the download page serves; replaced every release |
| `kotahub_<version>_amd64.deb` / `..._win64.msi` | immutable archive for support |

The unversioned names are deliberate: a release never needs an edit to the download page, the
allow-list or a properties file. Bump `<version>` in `pom.xml`; nothing else changes.

Repository secrets for the upload (Settings → Secrets and variables → Actions). Without them the
build still succeeds and the upload step skips with a warning:

| Secret | Value |
|---|---|
| `AWS_ACCESS_KEY_ID` | key for a deploy user with `s3:PutObject` on the bucket |
| `AWS_SECRET_ACCESS_KEY` | its secret |
| `AWS_REGION` | `eu-north-1` |
| `AWS_S3_BUCKET` | `elasticbeanstalk-eu-north-1-124355652624` |

Use a dedicated deploy user limited to that bucket, not an admin key.

## First run

A machine with no licence on file opens the setup wizard rather than a bare key field:

1. **Welcome** - what the till needs: a licence key, and a printer that is switched on.
2. **Licence** - the key, checked against Hub. Continue stays shut until it verifies, so a shop
   cannot reach the counter with no session. A refusal says whether to renew, retry, or check the
   connection rather than "licence is not valid", which was the same text for all three.
3. **Printer** - the same controls Settings uses (see below), including the test slip. Skippable:
   the choice can be made later.
4. **Ready** - the shop name, the licence state and the printer, so both are confirmed before the
   doors open.

Only the licence is a hard prerequisite. Everything else can be changed afterwards.

## Starting a till

An active internet connection and a valid Hub licence are required to open a terminal
session. Kotahub verifies the key online, exchanges it for the existing desktop token,
loads the authenticated shop profile, and then opens the POS. A failed or offline
verification does not open the terminal.

The key only has to be typed once. After a successful activation it is remembered in
`~/.kotahub/session.properties` (readable only by the account that runs the till) and the
next start goes straight to the counter. The file is never treated as an entitlement:
every start still asks Hub, and while the till is open the licence is re-checked every five
minutes.

If Hub says the licence is no longer active, selling is paused:

- at start-up the licence gate returns with the remembered key filled in and the reason on
  screen, so renewing in Hub and pressing the button is the whole recovery;
- mid-shift the terminal is covered by a *Licence inactive* card, and the order on the
  counter, the open-order list and the outbox all stay alive underneath. Once the licence
  checks out again, the cashier continues exactly where they left off.

Nothing is lost by a lapse: completed sales live in Hub and unsent ones wait in the outbox,
so re-subscribing restores access without re-entering keys or re-ringing up the order.
`Sign off` in the header forgets the key on this machine and returns to the gate - use it
when the till changes hands.

The order in progress is written to `~/.kotahub/cart.properties` as it is rung up and
deleted the moment the sale is accepted, so a crash or a closed lid does not cost the
customer their order.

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

## Finding an item

The till is worked from one line above the catalogue: scan a barcode, or type a name. A
scanner gun is a keyboard, so it types into that box and presses Enter. Enter adds the item
when exactly one matches; with several matches the grid narrows and the cashier chooses,
because guessing would put the wrong product on a bill the customer is watching.

A barcode is matched exactly, never by prefix - barcodes are numbered in runs, so a prefix
match would add the neighbour's item. A code the cached catalogue does not have is still
sent to Hub once, because stock may have been added from the dashboard since the last
refresh.

This works the same way in a kitchen. A prepared meal has no barcode, so in food service
the barcode branch simply never hits and typing filters by name. Barcoded things a kitchen
also sells - a cold drink, a packet of chips - are added in Hub under **Inventory →
Counter**, and that is the only place a kitchen has anything for a scanner to find.

## Receipts and the printer

**Settings** in the header sets which printer receipts go to and how wide the roll is.
Both are saved in `~/.kotahub/hub.properties` alongside the Hub URL, which is why saving
never rewrites the file wholesale.

- **Printer** - a receipt printer is usually the one holding a roll. Left on *System
  default*, the job goes wherever the operating system sends it, which is how a till with
  two printers produced slips on the wrong one. If the saved printer is later uninstalled,
  printing falls back to the default rather than failing, and the settings screen says the
  name is gone.
- **Paper width** - 80 mm is standard; the small cheap printers take 58 mm. Drawing an
  80 mm layout on a 58 mm roll clips the right-hand edge of every line, and nothing on
  screen shows it. The default is 80 mm.
- **Print test slip** prints the printer name, the width in force, and the widest line a
  receipt actually uses - so a clipped edge is visible before a customer sees one. It saves
  first, so what is tested is what was chosen.

The same values can be set without the screen, for a rollout that provisions machines by
script. `kotahub.print.widthMm` also accepts a system property or `KOTAHUB_PRINT_WIDTH_MM`;
the printer name is read from the file only, so a developer override cannot look like a
shop's saved choice:

```properties
kotahub.print.printerName=XP-58
kotahub.print.widthMm=58
```

## Tests

```sh
mvn test
```

Covers the remembered activation, the in-progress order and their failure modes - a corrupt
file must ask for the key again rather than stop the till, and a paid order must never come
back as a duplicate.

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
