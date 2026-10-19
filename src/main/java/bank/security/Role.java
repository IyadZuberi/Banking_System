package bank.security;

/** What a signed-in staff member is allowed to do. */
public enum Role {
    ADMIN("Administrator", true, true, true),
    MANAGER("Manager", true, true, true),
    TELLER("Teller", false, false, false);

    private final String label;
    private final boolean manageBranches;
    private final boolean removeCustomers;
    private final boolean runPeriodEnd;

    Role(String label, boolean manageBranches, boolean removeCustomers, boolean runPeriodEnd) {
        this.label = label;
        this.manageBranches = manageBranches;
        this.removeCustomers = removeCustomers;
        this.runPeriodEnd = runPeriodEnd;
    }

    public boolean canManageBranches() {
        return manageBranches;
    }

    public boolean canRemoveCustomers() {
        return removeCustomers;
    }

    public boolean canRunPeriodEnd() {
        return runPeriodEnd;
    }

    @Override
    public String toString() {
        return label;
    }
}
