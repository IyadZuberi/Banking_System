package bank.model;

/** Thrown when input is missing or invalid. */
public class ValidationException extends BankException {
    public ValidationException(String message) {
        super(message);
    }
}
