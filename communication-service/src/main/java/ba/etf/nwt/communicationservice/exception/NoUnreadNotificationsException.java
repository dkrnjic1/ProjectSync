package ba.etf.nwt.communicationservice.exception;

public class NoUnreadNotificationsException extends RuntimeException {
    public NoUnreadNotificationsException(Long userId) {
        super("No unread notifications for user with id " + userId);
    }
}