package api;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import com.google.gson.JsonParseException;

/** Durable, per-user queue of Hub-compatible sale requests awaiting synchronization. */
public final class SaleOutbox {
    private static final Logger LOGGER = Logger.getLogger(SaleOutbox.class.getName());
    private static final Gson GSON = new Gson();
    private static final Type REQUEST_LIST_TYPE = new TypeToken<List<HubSaleRequest>>() { }.getType();
    private static final Path FILE = Path.of(System.getProperty("user.home"),
            ".kotahub", "outbox", "sales.json");

    public synchronized void enqueue(HubSaleRequest request) throws IOException {
        List<HubSaleRequest> requests = read();
        boolean alreadyQueued = requests.stream()
                .anyMatch(existing -> request.requestId.equals(existing.requestId));
        if (!alreadyQueued) {
            requests.add(request);
            write(requests);
        }
    }

    public synchronized int pendingCount() {
        try {
            return read().size();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Unable to read the pending Kotahub sale outbox", e);
            return 1;
        }
    }

    public synchronized int synchronize(HubApiClient client, String token) throws HubApiException {
        List<HubSaleRequest> requests;
        try {
            requests = read();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Unable to read the pending Kotahub sale outbox", e);
            return 0;
        }
        int synchronizedCount = 0;
        for (HubSaleRequest request : new ArrayList<>(requests)) {
            try {
                client.submitSale(token, request);
                requests.removeIf(existing -> request.requestId.equals(existing.requestId));
                write(requests);
                synchronizedCount++;
            } catch (HubApiException e) {
                if (e.getStatusCode() == 401) {
                    throw e;
                }
                // Preserve permanent rejections for operator follow-up without blocking later sales.
                if (e.getStatusCode() == 403 || e.isRetryable()) {
                    LOGGER.log(Level.WARNING, "Hub refused or deferred a pending Kotahub sale "
                            + request.requestId, e);
                    break;
                }
                LOGGER.log(Level.SEVERE, "Hub rejected a pending Kotahub sale "
                        + request.requestId + "; it remains in the outbox", e);
            } catch (IOException e) {
                LOGGER.log(Level.SEVERE, "Unable to update the pending Kotahub sale outbox", e);
                break;
            }
        }
        return synchronizedCount;
    }

    public synchronized void remove(String requestId) throws IOException {
        List<HubSaleRequest> requests = read();
        requests.removeIf(existing -> requestId.equals(existing.requestId));
        write(requests);
    }

    private List<HubSaleRequest> read() throws IOException {
        if (!Files.isRegularFile(FILE)) {
            return new ArrayList<>();
        }
        try {
            List<HubSaleRequest> requests = GSON.fromJson(
                    Files.readString(FILE, StandardCharsets.UTF_8), REQUEST_LIST_TYPE);
            if (requests == null) {
                return new ArrayList<>();
            }
            if (requests.stream().anyMatch(request -> request == null
                    || request.requestId == null || request.items == null)) {
                throw new IOException("Pending sale outbox contains an incomplete request.");
            }
            return new ArrayList<>(requests);
        } catch (JsonParseException | IllegalStateException e) {
            throw new IOException("Unable to read the pending sale outbox; existing data was preserved.", e);
        }
    }

    private void write(List<HubSaleRequest> requests) throws IOException {
        Files.createDirectories(FILE.getParent());
        Path temporary = FILE.resolveSibling("sales.tmp");
        Files.writeString(temporary, GSON.toJson(requests), StandardCharsets.UTF_8);
        try {
            Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicMoveUnsupported) {
            Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
