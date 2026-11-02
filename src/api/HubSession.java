package api;

import java.util.Objects;

/** In-memory authenticated desktop session. Tokens are never persisted by the client. */
public final class HubSession {
    private final String accessToken;
    private final HubShopProfile shopProfile;
    private final String licenseKey;

    public HubSession(String accessToken, HubShopProfile shopProfile, String licenseKey) {
        this.accessToken = Objects.requireNonNull(accessToken, "accessToken");
        this.shopProfile = Objects.requireNonNull(shopProfile, "shopProfile");
        this.licenseKey = Objects.requireNonNull(licenseKey, "licenseKey");
    }

    public String getAccessToken() {
        return accessToken;
    }

    public HubShopProfile getShopProfile() {
        return shopProfile;
    }

    public String getLicenseKey() {
        return licenseKey;
    }
}
