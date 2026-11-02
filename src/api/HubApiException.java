package api;

/** An HTTP or transport failure returned by the Hub client. */
public class HubApiException extends Exception {
    private final int statusCode;
    private final boolean retryable;

    public HubApiException(String message, int statusCode, boolean retryable) {
        super(message);
        this.statusCode = statusCode;
        this.retryable = retryable;
    }

    public HubApiException(String message, Throwable cause) {
        super(message, cause);
        this.statusCode = 0;
        this.retryable = true;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
