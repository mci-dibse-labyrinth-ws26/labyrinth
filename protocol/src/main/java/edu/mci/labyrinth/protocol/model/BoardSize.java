package edu.mci.labyrinth.protocol.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The board dimensions of a game; rows and columns may differ.
 *
 * <p>The range is not checked here: the standard requires the server to answer an invalid size
 * with {@code INVALID_CONFIG}. An exception in this record would lead to
 * {@code INVALID_COMMAND} instead.
 * @param rows number of rows; odd and between 3 and 15
 * @param cols number of columns; odd and between 3 and 15
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BoardSize(
    @JsonProperty(value = "rows", required = true)
    int rows,

    @JsonProperty(value = "cols", required = true)
    int cols
) {
}
