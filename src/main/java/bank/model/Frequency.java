package bank.model;

/** How often a standing order is paid. */
public enum Frequency {
    WEEKLY("Weekly"),
    MONTHLY("Monthly");

    private final String label;

    Frequency(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
