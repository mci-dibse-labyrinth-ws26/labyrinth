
package edu.mci.labyrinth.core;

/**
 * Exception for invalid tile push requests (V-05 to V-07).
 */
public class InvalidPushException extends IllegalArgumentException {

    /**
     * Creates an exception with the given message.
     *
     * @param message description of the invalid push
     */
    public InvalidPushException(String message) {
        super(message);
    }
}
