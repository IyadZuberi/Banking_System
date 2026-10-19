package bank.ui;

import bank.model.AuditEntry;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** The record of who did what, newest first. */
final class AuditPanel extends JPanel {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final BankContext context;
    private final JTextField search = new JTextField(24);
    private final RowTableModel<AuditEntry> model;

    AuditPanel(BankContext context) {
        super(new BorderLayout(10, 10));
        this.context = context;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        model = new RowTableModel<>(new String[] {"When", "User", "Action"},
                List.<Function<AuditEntry, Object>>of(
                        e -> e.time().format(TIME),
                        AuditEntry::user,
                        AuditEntry::action));
        var table = Ui.table(model);
        table.setAutoCreateRowSorter(false);
        table.getColumnModel().getColumn(0).setPreferredWidth(160);
        table.getColumnModel().getColumn(2).setPreferredWidth(520);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search the audit trail:"));
        top.add(search);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                reload();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                reload();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                reload();
            }
        });

        add(top, BorderLayout.NORTH);
        add(Ui.scroll(table, 900, 400), BorderLayout.CENTER);
        context.onChange(this::reload);
        reload();
    }

    private void reload() {
        String q = search.getText().trim().toLowerCase(Locale.ROOT);
        List<AuditEntry> shown = new ArrayList<>();
        for (AuditEntry entry : context.bank().auditLog()) {
            if (q.isEmpty() || entry.user().toLowerCase(Locale.ROOT).contains(q)
                    || entry.action().toLowerCase(Locale.ROOT).contains(q)) {
                shown.add(entry);
            }
        }
        Collections.reverse(shown);
        model.setRows(shown);
    }
}
