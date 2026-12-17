package uz.imona.educenter.common;

/** The request breaks a center rule: full group, wrong lesson day, overpayment. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
