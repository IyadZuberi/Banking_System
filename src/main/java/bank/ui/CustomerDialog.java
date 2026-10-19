package bank.ui;

import bank.model.Address;
import bank.model.Customer;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.time.LocalDate;

/** Add or edit a customer. */
final class CustomerDialog extends JDialog {

    private final JTextField firstName = new JTextField(20);
    private final JTextField surname = new JTextField(20);
    private final JTextField dateOfBirth = new JTextField("1990-01-01", 20);
    private final JTextField line1 = new JTextField(20);
    private final JTextField line2 = new JTextField(20);
    private final JTextField town = new JTextField(20);
    private final JTextField postCode = new JTextField(20);
    private final JTextField country = new JTextField("UK", 20);

    private final BankContext context;
    private final Customer existing;

    CustomerDialog(Component parent, BankContext context, Customer existing) {
        super(javax.swing.SwingUtilities.getWindowAncestor(parent),
                existing == null ? "Add customer" : "Edit customer", ModalityType.APPLICATION_MODAL);
        this.context = context;
        this.existing = existing;
        if (existing != null) {
            firstName.setText(existing.getFirstName());
            surname.setText(existing.getSurname());
            dateOfBirth.setText(existing.getDateOfBirth().toString());
            Address a = existing.getAddress();
            line1.setText(a.line1());
            line2.setText(a.line2());
            town.setText(a.town());
            postCode.setText(a.postCode());
            country.setText(a.country());
        }
        add(Ui.form(new String[] {"First name", "Surname", "Date of birth (YYYY-MM-DD)", "Address line 1",
                        "Address line 2", "Town", "Post code", "Country"},
                new javax.swing.JComponent[] {firstName, surname, dateOfBirth, line1, line2, town, postCode, country}),
                BorderLayout.CENTER);

        JButton save = new JButton("Save");
        JButton cancel = new JButton("Cancel");
        save.addActionListener(e -> save());
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancel);
        buttons.add(save);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(save);
        pack();
        setLocationRelativeTo(parent);
    }

    private void save() {
        Address address = new Address(line1.getText().trim(), line2.getText().trim(), town.getText().trim(),
                postCode.getText().trim(), country.getText().trim());
        String audit = (existing == null ? "Added customer " : "Updated customer ") + firstName.getText().trim()
                + " " + surname.getText().trim();
        boolean ok = context.attempt(this, audit, () -> {
            LocalDate dob = LocalDate.parse(dateOfBirth.getText().trim());
            if (existing == null) {
                context.bank().addCustomer(firstName.getText(), surname.getText(), dob, address);
            } else {
                context.bank().updateCustomer(existing.getId(), firstName.getText(), surname.getText(), dob, address);
            }
        });
        if (ok) {
            dispose();
        }
    }
}
