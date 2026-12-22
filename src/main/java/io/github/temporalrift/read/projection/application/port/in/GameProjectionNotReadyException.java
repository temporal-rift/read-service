package io.github.temporalrift.read.projection.application.port.in;

/** The participant snapshot needs an authoritative start or opening fact before it can be served. */
public class GameProjectionNotReadyException extends RuntimeException {

    public GameProjectionNotReadyException() {
        super("Game state is not ready. Retry shortly.");
    }
}
