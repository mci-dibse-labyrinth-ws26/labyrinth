package edu.mci.labyrinth.protocol.directory;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.util.List;

/**
 * Converts the directory data types between Java objects and JSON text.
 *
 * <p>Server and client share this class, so both read and write the same JSON. Unknown fields
 * are ignored, so a newer directory with additional fields does not break the game.
 */
public final class DirectoryJson {

    /** Jackson reads and writes records without any annotations. */
    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /** Tells Jackson the element type of a JSON array of servers. */
    private static final TypeReference<List<GetServerResponse>> SERVER_LIST =
            new TypeReference<List<GetServerResponse>>() {
            };

    private DirectoryJson() {
    }

    /**
     * Converts a request object to JSON text.
     *
     * @param value the object to convert, for example a {@link RegisterServerRequest}
     * @return the JSON text
     * @throws IOException if the object cannot be converted
     */
    public static String toJson(Object value) throws IOException {
        return MAPPER.writeValueAsString(value);
    }

    /**
     * Reads a single JSON object.
     *
     * @param json the JSON text
     * @param type the expected type, for example {@code RegisterServerResponse.class}
     * @param <T>  the expected type
     * @return the object read from the text
     * @throws IOException if the text is no valid JSON of the expected type
     */
    public static <T> T fromJson(String json, Class<T> type) throws IOException {
        return MAPPER.readValue(json, type);
    }

    /**
     * Reads the server list returned by {@code GET /api/servers}.
     *
     * @param json the JSON array
     * @return the servers in the order of the directory
     * @throws IOException if the text is no valid server list
     */
    public static List<GetServerResponse> serverListFromJson(String json) throws IOException {
        return MAPPER.readValue(json, SERVER_LIST);
    }
}
