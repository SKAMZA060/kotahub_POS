package api;

import java.util.ArrayList;
import java.util.List;

/** Mirrors the Hub's {@code PaymentDtos.Capabilities}: what this shop can actually charge today. */
public class HubPaymentCapabilities {

    public boolean mfaEnabled;
    public boolean integratedPaymentsAvailable;
    public boolean recordedCheckoutOnly;
    public String reason;
    public String preferredProvider;
    public List<Provider> providers = new ArrayList<>();

    public static class Provider {
        public String id;
        public String displayName;
        public List<String> capabilities;
        public boolean integrated;

        /** How a gateway is written for a person, falling back to the id when unnamed. */
        public String label() {
            return displayName == null || displayName.isBlank() ? id : displayName;
        }
    }

    /** True when no gateway may be used, so the payment has to be recorded by hand. */
    public boolean isRecordedOnly() {
        return recordedCheckoutOnly || !integratedPaymentsAvailable;
    }

    /** Providers the till may offer to charge through. Never null. */
    public List<Provider> chargeable() {
        List<Provider> usable = new ArrayList<>();
        if (providers != null) {
            for (Provider provider : providers) {
                if (provider != null && provider.integrated && provider.id != null
                        && !provider.id.isBlank()) {
                    usable.add(provider);
                }
            }
        }
        return usable;
    }

    public boolean canCharge() {
        return !isRecordedOnly() && !chargeable().isEmpty();
    }
}
