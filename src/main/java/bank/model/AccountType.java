package bank.model;

/** The kinds of account a customer can open. */
public enum AccountType {
    CURRENT("Current account"),
    ISA("ISA"),
    SAVINGS("Savings account");

    private final String label;

    AccountType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
