package madstodolist.service;

public class IaServiceException extends RuntimeException {

    public IaServiceException(String message) {
        super(message);
    }

    public IaServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
