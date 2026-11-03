package api;

import java.net.URI;

/** Runtime configuration for the Kotahub desktop client. */
public final class HubConfig {
    private static final String DEFAULT_BASE_URL = "https://myspazapos.co.za";

    private HubConfig() {
    }

    public static String baseUrl() {
        String configured = System.getProperty("kotahub.hub.baseUrl");
        if (configured == null || configured.isBlank()) {
            configured = System.getenv("KOTAHUB_HUB_BASE_URL");
        }
        if (configured == null || configured.isBlank()) {
            configured = DEFAULT_BASE_URL;
        }

        return validateBaseUrl(configured);
    }

    static String validateBaseUrl(String configured) {
        String normalized = configured.trim().replaceAll("/+$", "");
        URI uri = URI.create(normalized);
        if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException(
                    "Hub base URL must be an http(s) URL without credentials, query, or fragment");
        }
        if ("http".equalsIgnoreCase(uri.getScheme())) {
            String host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
            if (!isLoopback(host)) {
                if (!isPrivateNetwork(host)) {
                    throw new IllegalArgumentException(
                            "Refusing to send licence keys, tokens, or sales to a public HTTP host; configure HTTPS.");
                }
                if (!insecurePrivateNetworkAllowed()) {
                    throw new IllegalArgumentException(
                            "Plain HTTP to a private Hub is disabled. Use HTTPS or explicitly opt in with "
                                    + "KOTAHUB_ALLOW_INSECURE=true / -Dkotahub.allowInsecure=true.");
                }
            }
        }
        return normalized;
    }

    private static boolean isLoopback(String host) {
        String normalized = stripIpv6Brackets(host);
        return normalized.equals("localhost") || normalized.endsWith(".localhost")
                || normalized.equals("::1") || ipv4StartsWith(normalized, 127);
    }

    private static boolean isPrivateNetwork(String host) {
        String normalized = stripIpv6Brackets(host);
        if (normalized.endsWith(".local") || !normalized.contains(".")) {
            return true;
        }
        if (normalized.startsWith("fc") || normalized.startsWith("fd")
                || normalized.startsWith("fe80:")) {
            return true;
        }
        int[] octets = parseIpv4(normalized);
        if (octets == null) {
            return false;
        }
        int first = octets[0];
        int second = octets[1];
        return first == 10 || first == 192 && second == 168
                || first == 172 && second >= 16 && second <= 31
                || first == 169 && second == 254;
    }

    private static boolean ipv4StartsWith(String host, int octet) {
        int[] address = parseIpv4(host);
        return address != null && address[0] == octet;
    }

    private static int[] parseIpv4(String host) {
        String[] parts = host.split("\\.");
        if (parts.length != 4) {
            return null;
        }
        int[] octets = new int[4];
        try {
            for (int index = 0; index < parts.length; index++) {
                octets[index] = Integer.parseInt(parts[index]);
                if (octets[index] < 0 || octets[index] > 255) {
                    return null;
                }
            }
            return octets;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean insecurePrivateNetworkAllowed() {
        return Boolean.getBoolean("kotahub.allowInsecure")
                || "true".equalsIgnoreCase(System.getenv("KOTAHUB_ALLOW_INSECURE"));
    }

    private static String stripIpv6Brackets(String host) {
        return host.startsWith("[") && host.endsWith("]")
                ? host.substring(1, host.length() - 1) : host;
    }
}
