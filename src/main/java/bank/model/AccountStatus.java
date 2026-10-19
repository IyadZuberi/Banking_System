package bank.model;

/** Whether an account can be used. */
public enum AccountStatus {
    ACTIVE("Active"),
    FROZEN("Frozen"),
    CLOSED("Closed");

    private final String label;

    AccountStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
