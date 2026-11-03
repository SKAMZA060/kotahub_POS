package api;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Centralized typed HTTP boundary for the existing Hub desktop API. */
public final class HubApiClient {
    private static final Gson GSON = new Gson();
    private static final Type PRODUCT_LIST_TYPE = new TypeToken<List<HubProduct>>() { }.getType();
    private static final Type MEAL_LIST_TYPE = new TypeToken<List<HubMeal>>() { }.getType();
    private static final Type RECIPE_LIST_TYPE = new TypeToken<List<HubRecipeLine>>() { }.getType();
    private static final Type KITCHEN_LIST_TYPE = new TypeToken<List<HubKitchenOrder>>() { }.getType();
    private static final Type TILL_ORDER_LIST_TYPE = new TypeToken<List<HubTillOrder>>() { }.getType();
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);

    private final String baseUrl;
    private final HttpClient httpClient;

    public HubApiClient() {
        this(HubConfig.baseUrl());
    }

    HubApiClient(String baseUrl) {
        this.baseUrl = HubConfig.validateBaseUrl(baseUrl);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public HubSession openSession(String licenseKey) throws HubApiException {
        verifyLicense(licenseKey);
        String token = requestLicenseToken(licenseKey);
        HubShopProfile shop = getShopProfile(token);
        return new HubSession(token, shop, licenseKey);
    }

    public void verifyLicense(String licenseKey) throws HubApiException {
        JsonObject response = postJson("/api/desktop/license/verify",
                Map.of("licenseKey", licenseKey), null);
        if (!response.has("valid") || !response.get("valid").getAsBoolean()) {
            throw new HubApiException(errorMessage(response, "License verification failed"), 403, false);
        }
    }

    public String requestLicenseToken(String licenseKey) throws HubApiException {
        JsonObject response = postJson("/api/desktop/auth/token",
                Map.of("licenseKey", licenseKey), null);
        if (!response.has("token") || response.get("token").isJsonNull()) {
            throw new HubApiException(errorMessage(response, "Hub did not issue a terminal token"), 401, false);
        }
        return response.get("token").getAsString();
    }

    public HubShopProfile getShopProfile(String token) throws HubApiException {
        JsonObject response = getJson("/api/desktop/shop", token);
        return GSON.fromJson(response, HubShopProfile.class);
    }

    public List<HubProduct> getProducts(String token, boolean refresh) throws HubApiException {
        String body = request("GET", "/api/desktop/products?refresh=" + refresh, null, token);
        try {
            var response = new JsonParser().parse(body);
            if (response.isJsonArray()) {
                List<HubProduct> products = GSON.fromJson(response, PRODUCT_LIST_TYPE);
                return products == null ? new ArrayList<>() : products;
            }
            if (response.isJsonObject()) {
                throw new HubApiException(errorMessage(response.getAsJsonObject(),
                        "Hub returned an invalid product catalogue"), 502, true);
            }
        } catch (HubApiException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new HubApiException("Hub returned an invalid product catalogue", 502, true);
        }
        throw new HubApiException("Hub returned an invalid product catalogue", 502, true);
    }

    public HubProduct getProductByBarcode(String token, String barcode) throws HubApiException {
        String encoded = URLEncoder.encode(barcode, StandardCharsets.UTF_8).replace("+", "%20");
        JsonObject response = getJson("/api/desktop/products/barcode/" + encoded, token);
        return GSON.fromJson(response, HubProduct.class);
    }

    public HubSaleResponse submitSale(String token, HubSaleRequest sale) throws HubApiException {
        String response = request("POST", "/api/desktop/sales", GSON.toJson(sale), token);
        try {
            HubSaleResponse saleResponse = GSON.fromJson(response, HubSaleResponse.class);
            if (saleResponse == null || saleResponse.id == null || saleResponse.totalAmount == null) {
                throw new HubApiException("Hub returned an incomplete sale confirmation", 502, true);
            }
            return saleResponse;
        } catch (HubApiException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new HubApiException("Hub returned an invalid sale confirmation", 502, true);
        }
    }

    /** Recent orders that have not yet been cleared by this shop's till. */
    public List<HubTillOrder> getOpenOrders(String token, int limit) throws HubApiException {
        int safeLimit = Math.min(Math.max(limit, 1), 200);
        String body = request("GET", "/api/desktop/sales/open?limit=" + safeLimit, null, token);
        try {
            List<HubTillOrder> orders = GSON.fromJson(new JsonParser().parse(body), TILL_ORDER_LIST_TYPE);
            return orders == null ? new ArrayList<>() : orders;
        } catch (RuntimeException e) {
            throw new HubApiException("Hub returned an invalid open-order list", 502, true);
        }
    }

    /**
     * Marks a sale as cleared from the active order list.
     *
     * <p>The Hub retains the sale and its items in the ledger. A successful response is required
     * before the till removes the row from its local list.
     */
    public void clearSale(String token, long saleId) throws HubApiException {
        if (saleId <= 0) {
            throw new IllegalArgumentException("Sale id must be positive");
        }
        JsonObject response = postJson("/api/desktop/sales/" + saleId + "/clear", Map.of(), token);
        if (!response.has("id") || response.get("id").isJsonNull()
                || response.get("id").getAsLong() != saleId
                || !response.has("cleared") || !response.get("cleared").getAsBoolean()) {
            throw new HubApiException("Hub did not confirm that the order was cleared", 502, true);
        }
    }

    // ------------------------------------------------------------------ payments
    //
    // The till asks Hub to start a payment and receives a string to draw as a code. Hub is the only
    // party that holds the merchant's gateway key, so nothing below accepts or returns a secret.

    /** What this shop can charge right now, so the till never offers a method that cannot work. */
    public HubPaymentCapabilities getPaymentCapabilities(String token, String channel)
            throws HubApiException {
        String encoded = URLEncoder.encode(channel, StandardCharsets.UTF_8).replace("+", "%20");
        String body = request("GET",
                "/api/desktop/payments/capabilities?channel=" + encoded, null, token);
        try {
            HubPaymentCapabilities capabilities = GSON.fromJson(body, HubPaymentCapabilities.class);
            return capabilities == null ? new HubPaymentCapabilities() : capabilities;
        } catch (RuntimeException e) {
            throw new HubApiException("Hub returned invalid payment capabilities", 502, true);
        }
    }

    /**
     * Starts a payment for a sale that is already recorded.
     *
     * @param saleRequestId the idempotency key the sale was submitted with; the Hub reads the amount
     *     from that sale, never from this client
     */
    public HubPaymentIntent createPaymentIntent(String token, String saleRequestId, String provider,
            String channel) throws HubApiException {
        JsonObject payload = new JsonObject();
        payload.addProperty("saleRequestId", saleRequestId);
        payload.addProperty("provider", provider);
        payload.addProperty("channel", channel);
        payload.addProperty("clientIntentId", java.util.UUID.randomUUID().toString());
        return parsePaymentIntent(
                request("POST", "/api/desktop/payments/intents", payload.toString(), token));
    }

    /** Current state of one payment. Terminal states never change once reached. */
    public HubPaymentIntent getPaymentIntent(String token, long intentId) throws HubApiException {
        return parsePaymentIntent(
                request("GET", "/api/desktop/payments/intents/" + intentId, null, token));
    }

    /** Abandons a payment the customer walked away from, so it stops holding an intent open. */
    public void cancelPaymentIntent(String token, long intentId) throws HubApiException {
        request("POST", "/api/desktop/payments/intents/" + intentId + "/cancel", "{}", token);
    }

    /**
     * Records that a person checked the payment at the gateway and it went through.
     *
     * <p>Only used for an unsigned code, where nothing arrives to confirm it. The reason is required
     * and stored, because "I checked" is a claim that has to outlive the shift.
     */
    public HubPaymentIntent confirmPaymentManually(String token, long intentId, String reason)
            throws HubApiException {
        JsonObject payload = new JsonObject();
        payload.addProperty("reason", reason);
        return parsePaymentIntent(request("POST",
                "/api/desktop/payments/intents/" + intentId + "/confirm-manual",
                payload.toString(), token));
    }

    private static HubPaymentIntent parsePaymentIntent(String body) throws HubApiException {
        try {
            HubPaymentIntent intent = GSON.fromJson(body, HubPaymentIntent.class);
            if (intent == null || intent.id == null) {
                throw new HubApiException("Hub returned an incomplete payment", 502, true);
            }
            return intent;
        } catch (HubApiException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new HubApiException("Hub returned an invalid payment", 502, true);
        }
    }

    // ------------------------------------------------------------------ food service
    //
    // Everything below needs the Hub to have food service enabled for this shop. The Hub enforces
    // that itself (plan + the shop's own switch) and answers 403 or 409 otherwise, naming which of the
    // two is missing - so the client reports the reason rather than guessing.

    /** The menu: every meal with its cost, margin and whether it can be made right now. */
    public List<HubMeal> getMenu(String token) throws HubApiException {
        String body = request("GET", "/api/food/meals", null, token);
        try {
            List<HubMeal> meals = GSON.fromJson(new JsonParser().parse(body), MEAL_LIST_TYPE);
            return meals == null ? new ArrayList<>() : meals;
        } catch (RuntimeException e) {
            throw new HubApiException("Hub returned an invalid menu", 502, true);
        }
    }

    /** One meal's recipe, for showing "what is in this" at the till. */
    public List<HubRecipeLine> getRecipe(String token, long mealId) throws HubApiException {
        String body = request("GET", "/api/food/meals/" + mealId + "/recipe", null, token);
        try {
            List<HubRecipeLine> recipe = GSON.fromJson(new JsonParser().parse(body), RECIPE_LIST_TYPE);
            return recipe == null ? new ArrayList<>() : recipe;
        } catch (RuntimeException e) {
            throw new HubApiException("Hub returned an invalid recipe", 502, true);
        }
    }

    /** A fresh, short-lived URL for a meal photo. Null when the meal has none. */
    public String getMealImageUrl(String token, long mealId) throws HubApiException {
        try {
            JsonObject response = getJson("/api/food/meals/" + mealId + "/image-url", token);
            return response.has("url") && !response.get("url").isJsonNull()
                    ? response.get("url").getAsString() : null;
        } catch (HubApiException notFound) {
            if (notFound.getStatusCode() == 404) {
                return null;
            }
            throw notFound;
        }
    }

    /** The kitchen queue: service orders still waiting, oldest first. */
    public List<HubKitchenOrder> getKitchenQueue(String token) throws HubApiException {
        String body = request("GET", "/api/food/orders", null, token);
        try {
            List<HubKitchenOrder> queue = GSON.fromJson(new JsonParser().parse(body), KITCHEN_LIST_TYPE);
            return queue == null ? new ArrayList<>() : queue;
        } catch (RuntimeException e) {
            throw new HubApiException("Hub returned an invalid kitchen queue", 502, true);
        }
    }

    /**
     * Advances one order to its next state.
     *
     * <p>The Hub allows one step at a time and never backwards; an illegal move is 409, and the
     * message names what is allowed next. Treat that as a refusal to show, not as a reason to retry.
     */
    public HubKitchenOrder advanceOrder(String token, long orderId, String state) throws HubApiException {
        // PATCH, not POST: the Hub models this as a partial update of one field on an existing order.
        // A POST here would 405 and look like the order had vanished.
        String body = request("PATCH", "/api/food/orders/" + orderId + "/state",
                GSON.toJson(Map.of("state", state)), token);
        try {
            return GSON.fromJson(new JsonParser().parse(body), HubKitchenOrder.class);
        } catch (RuntimeException e) {
            throw new HubApiException("Hub returned an invalid order", 502, true);
        }
    }

    /** The printable kitchen ticket, as PDF bytes. */
    public byte[] getTicket(String token, long orderId) throws HubApiException {
        return requestBytes("/api/food/orders/" + orderId + "/ticket", "application/pdf", token);
    }

    private JsonObject getJson(String path, String token) throws HubApiException {
        String response = request("GET", path, null, token);
        return parseObjectOrArray(response);
    }

    private JsonObject postJson(String path, Object body, String token) throws HubApiException {
        return parseObjectOrArray(request("POST", path, GSON.toJson(body), token));
    }

    private String request(String method, String path, String body, String token) throws HubApiException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json");
        if (token != null && !token.isBlank()) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        }

        try {
            HttpResponse<String> response = httpClient.send(builder.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                int status = response.statusCode();
                String message = errorMessageFromBody(response.body(),
                        "Hub request failed (" + status + ")");
                boolean retryable = status == 408 || status == 429 || status >= 500;
                throw new HubApiException(message, status, retryable);
            }
            return response.body();
        } catch (IOException e) {
            throw new HubApiException("Could not reach Hub: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new HubApiException("Hub request was interrupted", e);
        }
    }

    private byte[] requestBytes(String path, String accept, String token) throws HubApiException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", accept)
                .GET();
        if (token != null && !token.isBlank()) {
            builder.header("Authorization", "Bearer " + token);
        }
        try {
            HttpResponse<byte[]> response = httpClient.send(builder.build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String message = errorMessageFromBody(
                        new String(response.body(), StandardCharsets.UTF_8),
                        "Hub request failed (" + response.statusCode() + ")");
                boolean retryable = response.statusCode() == 408 || response.statusCode() == 429
                        || response.statusCode() >= 500;
                throw new HubApiException(message, response.statusCode(), retryable);
            }
            return response.body();
        } catch (IOException e) {
            throw new HubApiException("Could not reach Hub: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new HubApiException("Hub request was interrupted", e);
        }
    }

    private static JsonObject parseObjectOrArray(String json) throws HubApiException {
        try {
            var parsed = new JsonParser().parse(json);
            if (parsed.isJsonObject()) {
                return parsed.getAsJsonObject();
            }
            if (parsed.isJsonArray()) {
                JsonObject wrapper = new JsonObject();
                wrapper.add("items", parsed.getAsJsonArray());
                return wrapper;
            }
            return new JsonObject();
        } catch (RuntimeException e) {
            throw new HubApiException("Hub returned an invalid JSON response", 502, true);
        }
    }

    private static String errorMessage(JsonObject response, String fallback) {
        if (response != null && response.has("error") && !response.get("error").isJsonNull()) {
            return response.get("error").getAsString();
        }
        return fallback;
    }

    private static String errorMessageFromBody(String body, String fallback) {
        try {
            var parsed = new JsonParser().parse(body);
            if (parsed.isJsonObject()) {
                return errorMessage(parsed.getAsJsonObject(), fallback);
            }
        } catch (RuntimeException ignored) {
            // HTTP status remains authoritative when an error body is empty or non-JSON.
        }
        return fallback;
    }
}
