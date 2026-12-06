package edu.mci.labyrinth.server;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

/**
 * Version of the server software, reported as {@code serverVersion} in {@code SERVER_INFO}
 * (A-46).
 *
 * <p>The build writes the project version from {@code gradle.properties} into the resource
 * {@code server-version.properties}, so the version is the same in the packaged server, with
 * {@code gradlew run} and in tests.
 */
public final class ServerVersion {

    private static final String RESOURCE = "server-version.properties";

    private ServerVersion() {
    }

    /**
     * Returns the version of the running server.
     *
     * @return the project version, for example {@code 0.1.0}
     * @throws IllegalStateException if the build did not provide the version
     */
    public static String current() {
        try (InputStream in = ServerVersion.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Resource " + RESOURCE + " is missing");
            }
            Properties properties = new Properties();
            properties.load(in);
            return properties.getProperty("version");
        } catch (IOException exception) {
            throw new UncheckedIOException("Resource " + RESOURCE + " cannot be read", exception);
        }
    }
}
