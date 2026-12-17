package uz.imona.educenter.common;

/** The request is valid but clashes with existing data (schedule clash, duplicate phone). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
