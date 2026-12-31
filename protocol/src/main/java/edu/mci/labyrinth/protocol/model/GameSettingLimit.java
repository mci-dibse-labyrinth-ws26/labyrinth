package edu.mci.labyrinth.protocol.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The allowed range of one game setting.
 * @param minimum smallest allowed value; optional, null when absent and then omitted
 * @param maximum largest allowed value; optional, null when there is no upper limit
 * and then omitted
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GameSettingLimit(
    Integer minimum,
    Integer maximum
) {
}
