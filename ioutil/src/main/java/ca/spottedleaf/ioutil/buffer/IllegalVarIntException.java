package ca.spottedleaf.ioutil.buffer;

public class IllegalVarIntException extends RuntimeException {

    public IllegalVarIntException() {
        super();
    }

    public IllegalVarIntException(final String message) {
        super(message);
    }

    public IllegalVarIntException(final String message, final Throwable cause) {
        super(message, cause);
    }

    public IllegalVarIntException(final Throwable cause) {
        super(cause);
    }
}
