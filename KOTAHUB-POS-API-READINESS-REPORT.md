# Kotahub POS API Readiness Report

**Purpose:** Summarize current Hub connectivity, corrections to the previous status
report, and the API/client work needed to complete the intended Kotahub POS.

## Executive summary

Kotahub is **wired to Hub APIs in source**, but this does not prove a live server
connection was tested. More importantly, the current terminal is **not barcode-first**:
it loads the generic Hub products catalogue when the POS opens and when it refreshes.
Although the client has a barcode-lookup method and Hub exposes a matching route, the
POS does not call it.

The intended product is a shop-specific till, not a generic retail catalogue. It needs
a custom mapping between the shop's inventory and the items/identifiers the till
recognizes. That mapping has not been implemented yet.

## Current integration status

| Area | Current status | Evidence / limitation |
|---|---|---|
| Licence validation | Implemented in client; matching Hub route exists | `POST /api/desktop/license/verify` |
| Terminal token | Implemented in client; matching Hub route exists | `POST /api/desktop/auth/token` |
| Shop information | Implemented and used for the POS header/receipt | `GET /api/desktop/shop` |
| Generic product catalogue | **Called by the POS today** | POS startup/refresh calls `GET /api/desktop/products?refresh=true` |
| Barcode lookup | Client method and Hub route exist, but **POS does not call it** | `GET /api/desktop/products/barcode/{barcode}` |
| Cash sales | Client submission/outbox and Hub route are present | `POST /api/desktop/sales`; request ID supports idempotent retries |
| Product images | Client can accept an optional image URL; Hub now sends `imageKey` on the product and a presigned `imageUrl` on each menu meal | Existing artwork remains the fallback for stocked products |
| Card payments | Not integrated into Kotahub | Hub payment endpoints exist, but Kotahub's card flow is disabled |
| Recent sales | Displayed for the current session only | No Hub-backed recent-sales retrieval is used by this terminal |
| Custom shop-to-till mapping | Not implemented | Required before generic Hub inventory can reliably represent this POS's sellable items |
| **Food service capability** | **Wired (client)** | `GET /api/desktop/shop` now returns `businessType` and `foodServiceEnabled`; the POS decides at session open which screens to build |
| **Food menu + availability** | **Wired (client)** | `GET /api/food/meals` → `HubMeal` incl. `unitCost`, `unitMargin`, `available`, `unavailableReason`, presigned `imageUrl` |
| **Recipes (read only)** | **Wired (client)** | `GET /api/food/meals/{id}/recipe` — recipes are edited in the Hub admin, never on the till |
| **Kitchen queue** | **Wired (client)** | `GET /api/food/orders` — oldest first, deliberately carries no prices |
| **Kitchen state** | **Wired (client)** | `PATCH /api/food/orders/{id}/state` — one step, never backwards; 409 names what is allowed next |
| **Kitchen ticket** | **Wired (client)** | `GET /api/food/orders/{id}/ticket` → PDF bytes |
| Food ordering | **Not built (UI)** | Needs `serviceMode` (EAT_IN/TAKEAWAY/DELIVERY) and, for eat-in, `tableNumber` on the sale |

## Food-service wiring (added)

The Hub now serves a second kind of catalogue row. The distinction is a single field and it is the
only thing the till needs to understand:

| | Stocked row | Prepared row (meal) |
|---|---|---|
| `prepared` | `false` | `true` |
| Has a shelf quantity | yes | **no** — always 0 |
| Has a barcode | yes | **no** |
| Ingredient deduction | none | the **Hub** explodes the recipe at sale time |
| Stock take / valuation | counted | never counted, never valued |

**The till never calculates a recipe.** It sends the meal's `productId` in the normal sale payload and
the Hub deducts the materials, composes `cost_at_sale` from them, and refuses the sale with a message
naming the short material (`"Not enough Polony to make Kota. Need 1, have 0."`). If the till did the
maths locally, a second terminal or a reinstall would hold a different copy of the recipe and stock
would drift with no way to tell which copy was right.

### Sale payload for a food order

```json
{
  "paymentMethod": "Cash",
  "totalAmount": 70.00,
  "requestId": "client-generated-uuid",
  "serviceMode": "TAKEAWAY",          // omit for a retail counter sale
  "tableNumber": null,                // required when serviceMode is EAT_IN
  "items": [ { "productId": 100, "quantity": 2 } ]
}
```

`requestId` must be sent on every sale. A dropped connection and a re-tap must not deduct ingredients
twice; the Hub returns the original sale for a repeated key.

### Response codes to handle

| Status | Meaning | Action |
|---|---|---|
| 400 | Material short / no recipe / recipe references a deleted material | Show the message verbatim — it names the material |
| 403 | Plan does not include food service | Food screens should not have been built |
| 409 | Illegal kitchen transition, **or** an idempotent sale replay | For a sale replay, treat as success |
| 502 | Hub unreachable or returned junk | Queue the sale in the outbox (already implemented) |

### Where the screens go

This repository is the API. The **kitchen board, the menu grid, service-mode selection and printer
handling belong in the Kotahub POS UI**, not here. `HubApiClient` now exposes every call those screens
need; nothing further is required from the Hub.

## Required work

### 1. Define and implement shop-specific item mapping — highest priority

Agree on how Hub inventory becomes a Kotahub sellable item. A shop may have ordinary
inventory, POS-specific mapped items, or both; the API must make that distinction
explicit rather than silently treating every inventory product as a till item.

Recommended contract:

- Provide a shop-scoped POS catalogue endpoint returning only items mapped/approved for
  sale in Kotahub.
- Provide barcode resolution against that mapping. A barcode should resolve to the
  canonical POS item and its linked inventory record, or return a clear not-found /
  unmapped result.
- Include stable IDs, display name, price, barcode/aliases, availability or stock
  policy, category, and optional image URL in the response.
- Define how duplicate barcodes, unmapped inventory, and inventory items without
  barcodes are handled.
- Keep mapping creation/maintenance in the appropriate Hub workflow; the till should
  consume the mapping, not invent it locally.

After the contract is agreed, change Kotahub so startup/refresh uses the mapped POS
catalogue (if the till needs a browsable catalogue), and scanning uses barcode
resolution. Do not remove the catalogue UI until it is clear whether operators still
need to browse mapped items.

### 2. Make barcode scanning the actual lookup path

The current barcode API method is not connected to the active POS flow. Wire the
scanner/input action to the mapping-aware barcode endpoint, add loading/not-found/
unmapped feedback, and ensure the resolved item is added to the cart using the
server-provided identity and price. Avoid treating the generic `/products/barcode`
route as the final mapping design until Hub's mapping rules are decided.

### 3. Add product image delivery

Add an image URL (or an agreed image reference that the client can retrieve) to the
mapped POS item response. The image must be accessible to authenticated terminals and
have a defined fallback when missing or unavailable. Kotahub already accepts an
optional `imageUrl`, but that field is currently absent from Hub's `ProductDTO`.

### 4. Integrate card payments, if card checkout is in scope

Hub exposes payment capability, intent, status, cancellation, and manual-confirmation
routes. Kotahub does not currently use them. Implement the provider-specific lifecycle
in the client and only record/confirm a sale according to the agreed payment success
state. Keep card checkout disabled until that flow is implemented and tested.

### 5. Decide which sale metadata must sync

The current sale request supports line items, payment method, total, and idempotency
`requestId`. If the business needs customer name, terminal identity, or local sale
time on Hub records, define and validate those fields in the API contract before
extending the client. The server should remain authoritative for final price/stock
validation.

### 6. Add Hub-backed recent sales only if persistence across sessions is required

Kotahub currently keeps recent till activity in memory for the active session. If
operators need history after restart or on another terminal, add an authorized,
shop-scoped desktop sales-history endpoint and load it in the client. Otherwise, the
session-only behavior can remain.

## Recommended implementation order

1. Agree on the inventory-to-POS mapping model, barcode rules, and sale/stock
   authority.
2. Implement the Hub mapped-item catalogue and barcode-resolution contract.
3. Wire Kotahub startup/browse and scanner flows to that contract; test mapped,
   unmapped, duplicate, unavailable, and offline cases.
4. Add image delivery and verify authenticated access/cache behavior.
5. Implement card payments only if required; otherwise keep card checkout unavailable.
6. Add sale metadata and persisted history only where business requirements call for
   them.

## Verification caveat

This report is based on source-code inspection of the Kotahub client and Hub backend.
It confirms route handlers and client call sites exist where stated; it does **not**
confirm a live deployment, credentials, database state, or successful end-to-end
requests. A live integration check still needs the configured Hub URL, a valid test
licence, and test-shop inventory/mapping data.
