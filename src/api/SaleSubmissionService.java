package api;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Submits sales immediately and retries durable queued requests with their original idempotency key. */
public final class SaleSubmissionService implements AutoCloseable {
    private static final Logger LOGGER = Logger.getLogger(SaleSubmissionService.class.getName());

    public enum Status {
        COMPLETED,
        QUEUED
    }

    public static final class Result {
        private final Status status;
        private final HubSaleResponse sale;

        private Result(Status status, HubSaleResponse sale) {
            this.status = status;
            this.sale = sale;
        }

        public static Result completed(HubSaleResponse sale) {
            return new Result(Status.COMPLETED, sale);
        }

        public static Result queued() {
            return new Result(Status.QUEUED, null);
        }

        public Status getStatus() {
            return status;
        }

        public HubSaleResponse getSale() {
            return sale;
        }
    }

    private final HubApiClient client;
    private final String licenseKey;
    private String token;
    private final SaleOutbox outbox;
    private final ScheduledExecutorService synchronizer;

    public SaleSubmissionService(HubApiClient client, HubSession session) {
        this.client = client;
        this.token = session.getAccessToken();
        this.licenseKey = session.getLicenseKey();
        this.outbox = new SaleOutbox();
        this.synchronizer = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "kotahub-sale-sync");
            thread.setDaemon(true);
            return thread;
        });
        synchronizer.scheduleWithFixedDelay(this::synchronizePending, 30, 30, TimeUnit.SECONDS);
    }

    public synchronized Result submit(HubSaleRequest sale) throws HubApiException, IOException {
        // Write ahead so an unexpected process exit cannot lose the idempotency key.
        outbox.enqueue(sale);
        try {
            HubSaleResponse response;
            try {
                response = client.submitSale(token, sale);
            } catch (HubApiException expiredToken) {
                if (expiredToken.getStatusCode() != 401) {
                    throw expiredToken;
                }
                token = client.requestLicenseToken(licenseKey);
                response = client.submitSale(token, sale);
            }
            outbox.remove(sale.requestId);
            return Result.completed(response);
        } catch (HubApiException e) {
            if (e.isRetryable()) {
                return Result.queued();
            }
            outbox.remove(sale.requestId);
            throw e;
        }
    }

    public int pendingCount() {
        return outbox.pendingCount();
    }

    private synchronized void synchronizePending() {
        if (outbox.pendingCount() > 0) {
            try {
                outbox.synchronize(client, token);
            } catch (HubApiException expiredToken) {
                if (expiredToken.getStatusCode() != 401) {
                    LOGGER.log(Level.WARNING, "Could not synchronize pending Kotahub sales", expiredToken);
                    return;
                }
                try {
                    token = client.requestLicenseToken(licenseKey);
                    outbox.synchronize(client, token);
                } catch (HubApiException stillUnavailable) {
                    LOGGER.log(Level.WARNING, "Pending Kotahub sales remain in the outbox", stillUnavailable);
                }
            }
        }
    }

    @Override
    public void close() {
        synchronizer.shutdownNow();
    }
}
