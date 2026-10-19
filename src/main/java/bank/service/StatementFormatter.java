package bank.service;

import bank.model.Account;
import bank.model.Customer;
import bank.model.Money;
import bank.model.Transaction;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Turns an account into a plain-text statement. */
public final class StatementFormatter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.UK);

    private StatementFormatter() {
    }

    public static String format(Customer owner, Account account) {
        StringBuilder out = new StringBuilder();
        out.append(account.type().label()).append("  ").append(account.getSortCode()).append("  ")
                .append(account.getAccountNumber()).append('\n');
        out.append("Holder: ").append(owner.fullName());
        if (account.isJoint()) {
            out.append(" (joint account)");
        }
        out.append("\nOpened: ").append(account.getOpenedOn().format(DATE)).append('\n');
        out.append("Balance: ").append(Money.format(account.getBalance())).append("\n\n");
        out.append(String.format("%-12s %-18s %12s %12s  %s%n", "Date", "Type", "Amount", "Balance", "Details"));
        for (Transaction t : account.transactions()) {
            out.append(String.format("%-12s %-18s %12s %12s  %s%n",
                    t.date().format(DATE), t.type().label(),
                    (t.type().isCredit() ? "+" : "-") + Money.format(t.amount()).replace("£", ""),
                    Money.format(t.balanceAfter()).replace("£", ""), t.description()));
        }
        if (account.transactions().isEmpty()) {
            out.append("(no transactions yet)\n");
        }
        return out.toString();
    }
}
