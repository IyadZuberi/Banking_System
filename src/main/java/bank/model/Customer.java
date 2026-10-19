package bank.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** A bank customer and the accounts they hold. */
public class Customer {

    private String id;
    private String firstName;
    private String surname;
    private LocalDate dateOfBirth;
    private LocalDate customerSince;
    private Address address;
    private final List<Account> accounts = new ArrayList<>();

    protected Customer() {
        // for JSON
    }

    public Customer(String id, String firstName, String surname, LocalDate dateOfBirth,
                    LocalDate customerSince, Address address) {
        this.id = id;
        this.firstName = firstName;
        this.surname = surname;
        this.dateOfBirth = dateOfBirth;
        this.customerSince = customerSince;
        this.address = address;
    }

    public String getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getSurname() {
        return surname;
    }

    public String fullName() {
        return firstName + " " + surname;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public LocalDate getCustomerSince() {
        return customerSince;
    }

    public Address getAddress() {
        return address;
    }

    public int ageOn(LocalDate date) {
        return Period.between(dateOfBirth, date).getYears();
    }

    public void update(String firstName, String surname, LocalDate dateOfBirth, Address address) {
        this.firstName = firstName;
        this.surname = surname;
        this.dateOfBirth = dateOfBirth;
        this.address = address;
    }

    public List<Account> accounts() {
        return Collections.unmodifiableList(accounts);
    }

    public void addAccount(Account account) {
        accounts.add(account);
    }

    public int countOf(AccountType type) {
        int count = 0;
        for (Account account : accounts) {
            if (account.type() == type && account.getStatus() != AccountStatus.CLOSED) {
                count++;
            }
        }
        return count;
    }

    public Optional<Account> findAccount(String accountNumber) {
        return accounts.stream().filter(a -> a.getAccountNumber().equals(accountNumber)).findFirst();
    }

    public BigDecimal totalBalance() {
        BigDecimal total = Money.ZERO;
        for (Account account : accounts) {
            total = total.add(account.getBalance());
        }
        return total;
    }

    @Override
    public String toString() {
        return id + "  " + fullName();
    }
}
