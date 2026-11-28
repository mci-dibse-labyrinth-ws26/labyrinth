package edu.mci.labyrinth.protocol.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

/**
 * The complete board state with all tiles and the spare tile.
 * Corresponds to the schema {@code Board} in protocol standard 2.0.0.
 * @param rows number of rows
 * @param cols number of columns
 * @param tiles complete tile matrix, accessed as {@code tiles.get(row).get(column)}
 * @param spareTile tile outside the board that is inserted with the next push
 * @param lastPush most recent push; optional, null in the initial state and then omitted
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Board(
    @JsonProperty(value = "rows", required = true)
    int rows,

    @JsonProperty(value = "cols", required = true)
    int cols,

    @JsonProperty(value = "tiles", required = true)
    List<List<Tile>> tiles,

    @JsonProperty(value = "spareTile", required = true)
    Tile spareTile,

    @JsonInclude(JsonInclude.Include.NON_NULL)
    Push lastPush
) {

    /**
     * Validates the required properties and defensively copies the tile matrix.
     * @throws IllegalArgumentException if tiles is null or contains null rows or tiles,
     * or if spareTile is null
     */
    public Board {
        if (tiles == null) {
            throw new IllegalArgumentException("tiles must not be null");
        }

        if (tiles.stream().anyMatch(row -> row == null
            || row.stream().anyMatch(Objects::isNull))) {
            throw new IllegalArgumentException(
                "tiles must not contain null rows or tiles"
            );
        }

        if (spareTile == null) {
            throw new IllegalArgumentException("spareTile must not be null");
        }

        tiles = tiles.stream().map(List::copyOf).toList();
    }
}
