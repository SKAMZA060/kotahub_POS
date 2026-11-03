package api;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Runtime configuration for the Kotahub desktop client.
 *
 * <p>Where the terminal talks to is resolved once, in this order: the {@code kotahub.hub.baseUrl}
 * system property, the {@code KOTAHUB_HUB_BASE_URL} environment variable, the local config file at
 * {@code ~/.kotahub/hub.properties}, and finally the production Hub. The config file exists so a
 * developer can point a built jar at the Hub on their own machine without remembering a flag on
 * every launch - the property and variable still win, so a one-off override needs no edit.
 */
public final class HubConfig {
    private static final String DEFAULT_BASE_URL = "https://myspazapos.co.za";
    private static final String PROPERTY = "kotahub.hub.baseUrl";
    private static final String ENVIRONMENT = "KOTAHUB_HUB_BASE_URL";
    private static final String CONFIG_FILE_NAME = "hub.properties";

    private HubConfig() {
    }

    public static String baseUrl() {
        String configured = System.getProperty(PROPERTY);
        if (configured == null || configured.isBlank()) {
            configured = System.getenv(ENVIRONMENT);
        }
        if (configured == null || configured.isBlank()) {
            configured = fromConfigFile();
        }
        if (configured == null || configured.isBlank()) {
            configured = DEFAULT_BASE_URL;
        }

        return validateBaseUrl(configured);
    }

    /** The file read for a default base URL. Override it with {@code -Dkotahub.config=/path}. */
    public static Path configFile() {
        String override = System.getProperty("kotahub.config");
        if (override != null && !override.isBlank()) {
            return Path.of(override.trim());
        }
        return Path.of(System.getProperty("user.home", "."), ".kotahub", CONFIG_FILE_NAME);
    }

    /** {@code kotahub.hub.baseUrl} from the config file, or null when the file does not say. */
    private static String fromConfigFile() {
        Path file = configFile();
        if (!Files.isReadable(file)) {
            return null;
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
        } catch (IOException e) {
            // A broken or unreadable file must not stop the terminal opening: fall through to the
            // production default, which is the same answer as having no file at all.
            return null;
        }
        String configured = properties.getProperty(PROPERTY);
        return configured == null || configured.isBlank() ? null : configured.trim();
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
