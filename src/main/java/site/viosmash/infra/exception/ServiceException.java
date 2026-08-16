package site.viosmash.infra.exception;

public class ServiceException extends RuntimeException {

    public ServiceException(String msg) {
        super(msg);
    }
}
