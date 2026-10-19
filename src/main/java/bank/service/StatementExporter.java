package bank.service;

import bank.model.Account;
import bank.model.Transaction;

import java.util.List;

/** Turns an account's transactions into CSV that opens in a spreadsheet. */
public final class StatementExporter {

    private StatementExporter() {
    }

    public static String toCsv(Account account, List<Transaction> transactions) {
        StringBuilder out = new StringBuilder();
        out.append("Account,Date,Type,Amount,Balance,Details\r\n");
        for (Transaction t : transactions) {
            out.append(account.getAccountNumber()).append(',')
                    .append(t.date()).append(',')
                    .append(escape(t.type().label())).append(',')
                    .append(t.signedAmount().toPlainString()).append(',')
                    .append(t.balanceAfter().toPlainString()).append(',')
                    .append(escape(t.description())).append("\r\n");
        }
        return out.toString();
    }

    /** Quotes a value if it contains a comma, quote or line break. */
    static String escape(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
