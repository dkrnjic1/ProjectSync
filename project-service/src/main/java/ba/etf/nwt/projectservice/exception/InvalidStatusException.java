package ba.etf.nwt.projectservice.exception;



public class InvalidStatusException extends RuntimeException {
    public InvalidStatusException(String message) {
        super(message);
    }
}