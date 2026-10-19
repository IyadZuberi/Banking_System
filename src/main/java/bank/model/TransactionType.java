package bank.model;

/** Kinds of entry on an account statement. Amounts are always stored as positive numbers. */
public enum TransactionType {
    DEPOSIT("Deposit", true),
    WITHDRAWAL("Withdrawal", false),
    TRANSFER_IN("Transfer in", true),
    TRANSFER_OUT("Transfer out", false),
    FEE("Fee", false),
    INTEREST_PAID("Interest paid", true),
    INTEREST_CHARGED("Interest charged", false);

    private final String label;
    private final boolean credit;

    TransactionType(String label, boolean credit) {
        this.label = label;
        this.credit = credit;
    }

    /** True if this entry increases the balance. */
    public boolean isCredit() {
        return credit;
    }

    public String label() {
        return label;
    }
}
