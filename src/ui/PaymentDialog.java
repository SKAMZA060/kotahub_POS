package ui;

import api.HubApiClient;
import api.HubApiException;
import api.HubPaymentIntent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.image.BufferedImage;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import utils.QrImage;

/**
 * Takes a payment by showing the customer a code and waiting for the gateway to confirm it.
 *
 * <p>Confirmation comes from the server, never from this screen: the dialog polls the Hub and stops
 * at the first terminal state. Closing it without a payment cancels the intent, so a sale is never
 * left looking paid.
 *
 * <p>Mirrors the flow the other tills use - capabilities, then intent, then poll - because a shop
 * that reads the same way on every till is a shop whose cashiers stop asking which one to trust.
 */
public final class PaymentDialog extends JDialog {

    private static final Logger LOG = Logger.getLogger(PaymentDialog.class.getName());
    private static final int POLL_INTERVAL_MS = 3000;
    private static final int QR_PIXELS = 240;

    /** How a payment ended. */
    public enum Outcome {
        /** The gateway confirmed the money. */
        PAID,
        /** An unsigned code that a person checked against the customer's phone. */
        CONFIRMED_BY_HAND,
        /** No money moved: expired, failed, or dismissed by the operator. */
        NOT_PAID
    }

    /** What the caller needs to finish the sale. */
    public static final class Result {
        public final Outcome outcome;
        public final String provider;
        public final String paymentLink;
        public final String reason;

        private Result(Outcome outcome, String provider, String paymentLink, String reason) {
            this.outcome = outcome;
            this.provider = provider;
            this.paymentLink = paymentLink;
            this.reason = reason;
        }

        public boolean isPaid() {
            return outcome == Outcome.PAID || outcome == Outcome.CONFIRMED_BY_HAND;
        }

        /** No money moved, for a reason the caller has to report rather than hide. */
        public static Result notPaid(String provider, String reason) {
            return new Result(Outcome.NOT_PAID, provider, null, reason);
        }
    }

    private final HubApiClient client;
    private final String token;
    private final PaymentCallback callback;

    private volatile HubPaymentIntent intent;
    private volatile boolean expired;
    private volatile String paymentLink;

    private final AtomicBoolean settled = new AtomicBoolean(false);
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "kotahub-payment-poll");
        thread.setDaemon(true);
        return thread;
    });
    private ScheduledFuture<?> pollTask;

    private final JLabel qrLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel statusLabel = new JLabel("Waiting for payment...", SwingConstants.CENTER);
    private final JLabel amountLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel unsignedBanner = new JLabel("", SwingConstants.CENTER);
    private final JButton confirmButton = new JButton("Confirm receipt matches");

    /** Kept private: callers use {@link #collect}. */
    private interface PaymentCallback {
        void finished(Result result);
    }

    private PaymentDialog(Frame parent, HubApiClient client, String token, HubPaymentIntent intent,
            String providerLabel, PaymentCallback callback) {
        super(parent, "Take payment", true);
        this.client = client;
        this.token = token;
        this.intent = intent;
        this.callback = callback;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);
        buildUi(providerLabel);
        pack();
        setLocationRelativeTo(parent);
        startPolling();
        watchExpiry();
    }

    /**
     * Creates the payment and blocks until it is settled.
     *
     * <p>Call off the event-dispatch thread: it waits on a modal dialog.
     *
     * @param saleRequestId the idempotency key of the sale already recorded for this transaction
     */
    public static Result collect(Frame parent, HubApiClient client, String token,
            String saleRequestId, String providerId, String providerLabel) {
        HubPaymentIntent created;
        try {
            // The Hub reads the amount from the recorded sale, so a tampered till cannot underpay.
            created = client.createPaymentIntent(token, saleRequestId, providerId, "DESKTOP");
        } catch (HubApiException e) {
            return new Result(Outcome.NOT_PAID, providerId, null, e.getMessage());
        }

        if (created.code() == null) {
            safeCancel(client, token, created.id);
            return new Result(Outcome.NOT_PAID, providerId, null,
                    "The gateway returned no payment code.");
        }

        final Result[] holder = new Result[1];
        Runnable show = () -> {
            PaymentDialog dialog = new PaymentDialog(parent, client, token, created, providerLabel,
                    result -> holder[0] = result);
            dialog.setVisible(true);
            dialog.dispose();
        };

        if (SwingUtilities.isEventDispatchThread()) {
            show.run();
        } else {
            try {
                SwingUtilities.invokeAndWait(show);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                safeCancel(client, token, created.id);
                return new Result(Outcome.NOT_PAID, providerId, null, "Payment was interrupted.");
            } catch (java.lang.reflect.InvocationTargetException e) {
                safeCancel(client, token, created.id);
                return new Result(Outcome.NOT_PAID, providerId, null,
                        "Could not open the payment window.");
            }
        }
        return holder[0] == null
                ? new Result(Outcome.NOT_PAID, providerId, null, "Payment was not completed.")
                : holder[0];
    }

    private void buildUi(String providerLabel) {
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));

        JLabel title = new JLabel("Scan to pay with " + providerLabel);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        title.setHorizontalAlignment(SwingConstants.CENTER);

        JLabel hint = new JLabel("Ask the customer to scan this with their phone");
        hint.setFont(hint.getFont().deriveFont(11f));
        hint.setForeground(new Color(0x55, 0x5A, 0x66));
        hint.setHorizontalAlignment(SwingConstants.CENTER);

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        title.setAlignmentX(CENTER_ALIGNMENT);
        hint.setAlignmentX(CENTER_ALIGNMENT);
        header.add(title);
        header.add(Box.createVerticalStrut(3));
        header.add(hint);

        // A white plate keeps the code scannable whatever the till theme is.
        qrLabel.setOpaque(true);
        qrLabel.setBackground(Color.WHITE);
        qrLabel.setPreferredSize(new Dimension(QR_PIXELS + 20, QR_PIXELS + 20));
        qrLabel.setBorder(BorderFactory.createLineBorder(new Color(0xDD, 0xDD, 0xDD)));

        amountLabel.setFont(amountLabel.getFont().deriveFont(Font.BOLD, 22f));
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD, 12f));
        statusLabel.setForeground(new Color(0x1F, 0x6F, 0xE0));

        unsignedBanner.setVisible(false);
        unsignedBanner.setForeground(new Color(0xC0, 0x7A, 0x0A));
        unsignedBanner.setFont(unsignedBanner.getFont().deriveFont(11f));

        confirmButton.setVisible(false);
        confirmButton.setFocusPainted(false);
        confirmButton.addActionListener(e -> confirmByHand());

        JButton cancel = new JButton("Cancel payment");
        cancel.setFocusPainted(false);
        cancel.addActionListener(e -> finish(Outcome.NOT_PAID, "cancelled by the operator"));

        JPanel centre = new JPanel();
        centre.setLayout(new BoxLayout(centre, BoxLayout.Y_AXIS));
        java.awt.Component[] stack = {
            amountLabel, qrLabel, statusLabel, unsignedBanner, confirmButton, cancel
        };
        for (java.awt.Component component : stack) {
            if (component instanceof javax.swing.JComponent jc) {
                jc.setAlignmentX(CENTER_ALIGNMENT);
            }
            component.setMaximumSize(new Dimension(QR_PIXELS + 120, Short.MAX_VALUE));
            centre.add(component);
            centre.add(Box.createVerticalStrut(6));
        }

        root.add(header, BorderLayout.NORTH);
        root.add(centre, BorderLayout.CENTER);
        setContentPane(root);

        showCode();
    }

    private void showCode() {
        String code = intent.code();
        if (code == null) {
            finish(Outcome.NOT_PAID, "the gateway returned no payment code");
            return;
        }
        paymentLink = code;
        BufferedImage image;
        try {
            image = QrImage.render(code, QR_PIXELS);
        } catch (IllegalArgumentException e) {
            finish(Outcome.NOT_PAID, "the payment code could not be drawn");
            return;
        }
        qrLabel.setIcon(new ImageIcon(image));
        amountLabel.setText(formatAmount(intent.amountCents, intent.currency));

        if (intent.requiresManualConfirmation()) {
            // Nothing will confirm this by itself. Saying so is the whole safety property: the
            // cashier is the verification step and cannot perform it without knowing that.
            unsignedBanner.setText("<html><div style='width:280px;text-align:center;'>"
                    + "<b>Unsigned code</b><br/>The gateway did not sign this code, so the amount "
                    + "is not locked and nothing confirms it automatically.<br/>Check that the "
                    + "customer's screen shows this exact amount, then confirm below.</div></html>");
            unsignedBanner.setVisible(true);
            confirmButton.setVisible(true);
            statusLabel.setText("Waiting for the customer to pay");
            statusLabel.setForeground(new Color(0xC0, 0x7A, 0x0A));
            pack();
        }
    }

    private static String formatAmount(long cents, String currency) {
        String symbol = currency == null || "ZAR".equalsIgnoreCase(currency) ? "R" : currency + " ";
        return String.format("%s%.2f", symbol, cents / 100.0);
    }

    private void startPolling() {
        // An unsigned intent never confirms itself, so polling it would only burn the connection and
        // leave the cashier waiting on an answer that is not coming.
        if (intent.requiresManualConfirmation()) {
            return;
        }
        pollTask = poller.scheduleWithFixedDelay(this::pollOnce,
                POLL_INTERVAL_MS, POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    private void pollOnce() {
        if (settled.get()) {
            return;
        }
        try {
            HubPaymentIntent latest = client.getPaymentIntent(token, intent.id);
            SwingUtilities.invokeLater(() -> apply(latest));
        } catch (HubApiException e) {
            LOG.log(Level.FINE, "Payment poll failed for intent " + intent.id, e);
        }
    }

    private void apply(HubPaymentIntent latest) {
        if (settled.get() || latest == null) {
            return;
        }
        intent = latest;
        if (latest.isPaid()) {
            finish(Outcome.PAID, null);
        } else if (latest.isFailed()) {
            finish(Outcome.NOT_PAID, latest.failureReason == null
                    ? "the gateway refused the payment" : latest.failureReason);
        } else if (latest.isExpired()) {
            markExpired();
        } else if (latest.isCancelled()) {
            finish(Outcome.NOT_PAID, "the payment was cancelled");
        }
    }

    /**
     * Watches for the code going stale.
     *
     * <p>An unsigned intent is not polled, so without this a customer could pay a code that had
     * already lapsed and the cashier would have no idea the two no longer belonged together.
     */
    private void watchExpiry() {
        LocalDateTime deadline = parseExpiry(intent.expiresAt);
        if (deadline == null) {
            return;
        }
        long delay = Duration.between(LocalDateTime.now(), deadline).toMillis();
        if (delay <= 0) {
            SwingUtilities.invokeLater(this::markExpired);
            return;
        }
        poller.schedule(() -> SwingUtilities.invokeLater(this::markExpired), delay,
                TimeUnit.MILLISECONDS);
    }

    private static LocalDateTime parseExpiry(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void markExpired() {
        if (settled.get() || expired) {
            return;
        }
        expired = true;
        // A lapsed code must not be confirmable: the customer may have paid a different one.
        confirmButton.setEnabled(false);
        statusLabel.setText("This code expired");
        statusLabel.setForeground(new Color(0xD0, 0x3A, 0x3A));
        unsignedBanner.setText("<html><div style='width:280px;text-align:center;'>The code expired. "
                + "Check the customer's phone before taking payment again.</div></html>");
        unsignedBanner.setVisible(true);
        pack();
        finish(Outcome.NOT_PAID, "the payment code expired");
    }

    private void confirmByHand() {
        if (settled.get() || expired) {
            return;
        }
        String reason = JOptionPane.showInputDialog(this,
                "Confirm the customer's screen shows:\n" + amountLabel.getText()
                        + "\n\nWhy are you certain this payment went through?",
                "Confirm payment by hand", JOptionPane.QUESTION_MESSAGE);
        if (reason == null) {
            return;
        }
        if (reason.isBlank()) {
            // A bare "yes" cannot be audited later, so the reason is required rather than optional.
            JOptionPane.showMessageDialog(this, "A reason is required to confirm a payment by hand.",
                    "Reason required", JOptionPane.WARNING_MESSAGE);
            return;
        }
        confirmButton.setEnabled(false);
        statusLabel.setText("Recording the confirmation...");
        poller.execute(() -> {
            try {
                client.confirmPaymentManually(token, intent.id, reason.trim());
                SwingUtilities.invokeLater(() -> finish(Outcome.CONFIRMED_BY_HAND, null));
            } catch (HubApiException e) {
                SwingUtilities.invokeLater(() -> {
                    confirmButton.setEnabled(true);
                    statusLabel.setText("Could not confirm: " + e.getMessage());
                    statusLabel.setForeground(new Color(0xD0, 0x3A, 0x3A));
                });
            }
        });
    }

    private void finish(Outcome outcome, String reason) {
        if (!settled.compareAndSet(false, true)) {
            return;
        }
        if (pollTask != null) {
            pollTask.cancel(true);
        }
        if (outcome == Outcome.NOT_PAID) {
            // Leave nothing open on the server for a payment nobody made.
            final String failure = reason;
            poller.execute(() -> safeCancel(client, token, intent.id));
            deliver(new Result(outcome, intent.provider, null, failure));
        } else {
            deliver(new Result(outcome, intent.provider, paymentLink, null));
        }
        poller.shutdown();
        SwingUtilities.invokeLater(this::dispose);
    }

    private void deliver(Result result) {
        if (callback != null) {
            callback.finished(result);
        }
    }

    private static void safeCancel(HubApiClient client, String token, Long intentId) {
        if (intentId == null) {
            return;
        }
        try {
            client.cancelPaymentIntent(token, intentId);
        } catch (HubApiException e) {
            // Already terminal, or the network is gone. Neither is worth failing a print over.
            LOG.log(Level.FINE, "Could not cancel payment intent " + intentId, e);
        }
    }
}
