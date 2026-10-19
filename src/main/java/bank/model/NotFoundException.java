package bank.model;

/** Thrown when a customer, account or branch cannot be found. */
public class NotFoundException extends BankException {
    public NotFoundException(String message) {
        super(message);
    }
}
