package edu.mci.labyrinth.server.config;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Enumeration;
import java.util.Objects;

/**
 * Local values the game server needs for the shared directory server, besides its address in
 * {@link ServerSettings#directoryUrl()} (F-101, A-45).
 *
 * <p>Both values are read from {@code server.properties} only. The team key is secret: it must
 * never reach the public repository or the log, so {@link #toString()} hides it.
 *
 * @param apiKey team key sent as {@code X-API-Key}; empty if none is configured, then the server
 *               does not register
 * @param host   address the directory hands out to clients for this server
 */
public record DirectorySettings(String apiKey, String host) {

    /** Host used if the computer has no network address besides loopback. */
    static final String FALLBACK_HOST = "localhost";

    /**
     * Checks that both values are present.
     *
     * @throws NullPointerException if the key or the host is null
     */
    public DirectorySettings {
        Objects.requireNonNull(apiKey, "API key must not be null; use an empty text");
        Objects.requireNonNull(host, "Host must not be null");
    }

    /**
     * Returns whether a team key is configured. Without one the server runs without the
     * directory.
     *
     * @return {@code true} if the key is not blank
     */
    public boolean hasApiKey() {
        return !apiKey.isBlank();
    }

    /**
     * Returns the values as text without the team key, so the record can be logged safely.
     *
     * @return the host and whether a key is set
     */
    @Override
    public String toString() {
        String keyInfo;
        if (hasApiKey()) {
            keyInfo = "***";
        } else {
            keyInfo = "(none)";
        }
        return "DirectorySettings[apiKey=" + keyInfo + ", host=" + host + "]";
    }

    /**
     * Finds the default host of A-45: the first IPv4 address of this computer that is not a
     * loopback address such as {@code 127.0.0.1}.
     *
     * @return the address, or {@value #FALLBACK_HOST} if there is none
     */
    public static String defaultHost() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface networkInterface = interfaces.nextElement();
                if (!networkInterface.isUp() || networkInterface.isLoopback()) {
                    continue;
                }
                Enumeration<InetAddress> addresses = networkInterface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress address = addresses.nextElement();
                    if (address instanceof Inet4Address && !address.isLoopbackAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (SocketException exception) {
            // No access to the network interfaces: fall through to the fallback.
        }
        return FALLBACK_HOST;
    }
}
