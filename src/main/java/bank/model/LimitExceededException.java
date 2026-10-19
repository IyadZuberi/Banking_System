package bank.model;

/** Thrown when a deposit would break an account limit, such as the yearly ISA allowance. */
public class LimitExceededException extends BankException {
    public LimitExceededException(String message) {
        super(message);
    }
}
