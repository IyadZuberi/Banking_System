package bank.model;

/** Base class for every business-rule failure in the banking domain. */
public class BankException extends RuntimeException {
    public BankException(String message) {
        super(message);
    }
}
