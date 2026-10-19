package bank.model;

/** Thrown when an account does not hold enough money for a withdrawal or payment. */
public class InsufficientFundsException extends BankException {
    public InsufficientFundsException(String message) {
        super(message);
    }
}
