package bank.service;

import bank.model.Account;
import bank.model.AccountStatus;
import bank.model.AuditEntry;
import bank.model.BankException;
import bank.model.Frequency;
import bank.model.StandingOrder;
import bank.model.AccountType;
import bank.model.Address;
import bank.model.Branch;
import bank.model.CurrentAccount;
import bank.model.Customer;
import bank.model.IsaAccount;
import bank.model.Money;
import bank.model.NotFoundException;
import bank.model.SavingsAccount;
import bank.model.ValidationException;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The bank: branches, customers and their accounts, plus every operation the application offers.
 * All business rules are enforced here and in the account classes, never in the user interface.
 */
public class Bank {

    /** The most accounts of each type one customer may hold. */
    public static int maxPerCustomer(AccountType type) {
        return type == AccountType.SAVINGS ? 2 : 1;
    }

    public static final int ISA_MINIMUM_AGE = 18;
    private static final Pattern SORT_CODE = Pattern.compile("\\d{2}-\\d{2}-\\d{2}");

    private String name = "Demo Bank";
    private final List<Branch> branches = new ArrayList<>();
    private final List<Customer> customers = new ArrayList<>();
    private int nextCustomerNumber = 1;
    private long nextAccountNumber = 10_000_001L;
    private final List<StandingOrder> standingOrders = new ArrayList<>();
    private int nextStandingOrderId = 1;
    private final List<AuditEntry> auditLog = new ArrayList<>();

    @JsonIgnore
    private Clock clock = Clock.systemDefaultZone();

    public Bank() {
    }

    public Bank(String name) {
        this.name = name;
    }

    // ---------- Basics ----------

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = requireText(name, "Bank name");
    }

    /** Replaces the clock, so tests can control "today". */
    public void useClock(Clock clock) {
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public List<Branch> branches() {
        return Collections.unmodifiableList(branches);
    }

    public List<Customer> customers() {
        return Collections.unmodifiableList(customers);
    }

    // ---------- Branches ----------

    public Branch addBranch(String sortCode, String name, String manager, String openingHours, Address address) {
        String code = requireText(sortCode, "Sort code");
        if (!SORT_CODE.matcher(code).matches()) {
            throw new ValidationException("The sort code must look like 12-34-56.");
        }
        if (findBranch(code).isPresent()) {
            throw new ValidationException("A branch with sort code " + code + " already exists.");
        }
        Branch branch = new Branch(code, requireText(name, "Branch name"), manager, openingHours,
                address == null ? Address.empty() : address);
        branches.add(branch);
        return branch;
    }

    public Optional<Branch> findBranch(String sortCode) {
        return branches.stream().filter(b -> b.getSortCode().equals(sortCode)).findFirst();
    }

    public void removeBranch(String sortCode) {
        Branch branch = findBranch(sortCode)
                .orElseThrow(() -> new NotFoundException("No branch with sort code " + sortCode + "."));
        for (Customer customer : customers) {
            for (Account account : customer.accounts()) {
                if (account.getSortCode().equals(sortCode)) {
                    throw new ValidationException("The branch still has accounts and cannot be removed.");
                }
            }
        }
        branches.remove(branch);
    }

    // ---------- Customers ----------

    public Customer addCustomer(String firstName, String surname, LocalDate dateOfBirth, Address address) {
        validatePerson(firstName, surname, dateOfBirth);
        String id = String.format(Locale.ROOT, "C%05d", nextCustomerNumber++);
        Customer customer = new Customer(id, firstName.trim(), surname.trim(), dateOfBirth, today(),
                address == null ? Address.empty() : address);
        customers.add(customer);
        return customer;
    }

    public void updateCustomer(String customerId, String firstName, String surname, LocalDate dateOfBirth,
                               Address address) {
        validatePerson(firstName, surname, dateOfBirth);
        customer(customerId).update(firstName.trim(), surname.trim(), dateOfBirth,
                address == null ? Address.empty() : address);
    }

    /** Removes a customer. Every account they hold must be empty first. */
    public void removeCustomer(String customerId) {
        Customer customer = customer(customerId);
        for (Account account : customer.accounts()) {
            if (account.getBalance().signum() != 0) {
                throw new ValidationException("Account " + account.getAccountNumber()
                        + " still has a balance of " + Money.format(account.getBalance())
                        + ". Empty it before removing the customer.");
            }
        }
        customers.remove(customer);
    }

    public Customer customer(String customerId) {
        return customers.stream().filter(c -> c.getId().equals(customerId)).findFirst()
                .orElseThrow(() -> new NotFoundException("No customer with id " + customerId + "."));
    }

    /** Finds customers whose id, name or account number contains the text (case-insensitive). */
    public List<Customer> searchCustomers(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return List.copyOf(customers);
        }
        List<Customer> found = new ArrayList<>();
        for (Customer customer : customers) {
            boolean match = customer.getId().toLowerCase(Locale.ROOT).contains(q)
                    || customer.fullName().toLowerCase(Locale.ROOT).contains(q);
            for (Account account : customer.accounts()) {
                match |= account.getAccountNumber().contains(q);
            }
            if (match) {
                found.add(customer);
            }
        }
        return found;
    }

    // ---------- Accounts ----------

    public Account openAccount(String customerId, AccountType type, String sortCode,
                               BigDecimal openingDeposit, boolean joint) {
        Customer customer = customer(customerId);
        findBranch(sortCode).orElseThrow(() -> new NotFoundException("No branch with sort code " + sortCode + "."));
        if (customer.countOf(type) >= maxPerCustomer(type)) {
            throw new ValidationException(customer.fullName() + " already holds the maximum number of "
                    + type.label().toLowerCase(Locale.ROOT) + "s (" + maxPerCustomer(type) + ").");
        }
        if (type == AccountType.ISA && customer.ageOn(today()) < ISA_MINIMUM_AGE) {
            throw new ValidationException("An ISA can only be opened by a customer aged " + ISA_MINIMUM_AGE
                    + " or over.");
        }
        BigDecimal deposit = openingDeposit == null ? Money.ZERO : Money.round(openingDeposit);
        if (deposit.signum() < 0) {
            throw new ValidationException("The opening deposit cannot be negative.");
        }

        String number = String.valueOf(nextAccountNumber++);
        LocalDate today = today();
        Account account = switch (type) {
            case CURRENT -> new CurrentAccount(number, sortCode, today, joint);
            case ISA -> new IsaAccount(number, sortCode, today, joint);
            case SAVINGS -> new SavingsAccount(number, sortCode, today, joint);
        };
        if (deposit.signum() > 0) {
            account.deposit(deposit, today);   // may throw for an ISA, before the account is attached
        }
        customer.addAccount(account);
        return account;
    }

    public Optional<Account> findAccount(String accountNumber) {
        for (Customer customer : customers) {
            Optional<Account> found = customer.findAccount(accountNumber);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    public Account account(String accountNumber) {
        return findAccount(accountNumber)
                .orElseThrow(() -> new NotFoundException("No account with number " + accountNumber + "."));
    }

    public Customer ownerOf(String accountNumber) {
        for (Customer customer : customers) {
            if (customer.findAccount(accountNumber).isPresent()) {
                return customer;
            }
        }
        throw new NotFoundException("No account with number " + accountNumber + ".");
    }

    // ---------- Money movement ----------

    public void deposit(String accountNumber, BigDecimal amount) {
        account(accountNumber).deposit(amount, today());
    }

    public void withdraw(String accountNumber, BigDecimal amount) {
        account(accountNumber).withdraw(amount, today());
    }

    /**
     * Moves money between two accounts. Both sides are checked before anything changes, so a refused
     * transfer never leaves money missing from one account.
     */
    public void transfer(String fromAccountNumber, String toAccountNumber, BigDecimal amount) {
        transfer(fromAccountNumber, toAccountNumber, amount, null);
    }

    /** Same as {@link #transfer(String, String, BigDecimal)}, with a reference shown on both statements. */
    public void transfer(String fromAccountNumber, String toAccountNumber, BigDecimal amount, String reference) {
        transferOn(fromAccountNumber, toAccountNumber, amount, reference, today());
    }

    /** Transfers with an explicit posting date. Standing orders use it to post on their due date. */
    private void transferOn(String fromAccountNumber, String toAccountNumber, BigDecimal amount, String reference,
                            LocalDate date) {
        if (fromAccountNumber.equals(toAccountNumber)) {
            throw new ValidationException("Choose two different accounts.");
        }
        Account from = account(fromAccountNumber);
        Account to = account(toAccountNumber);
        from.validateWithdraw(amount, date);
        to.validateDeposit(amount, date);
        from.transferOut(amount, date, toAccountNumber, reference);
        to.transferIn(amount, date, fromAccountNumber, reference);
    }

    /** Posts interest and fees that are due on every account. Returns the number of entries added. */
    public int processPeriodEnd() {
        LocalDate today = today();
        int before = 0;
        int after = 0;
        for (Customer customer : customers) {
            for (Account account : customer.accounts()) {
                before += account.transactions().size();
                account.processPeriods(today);
                after += account.transactions().size();
            }
        }
        return after - before;
    }

    // ---------- Account administration ----------

    public void freezeAccount(String accountNumber) {
        account(accountNumber).freeze();
    }

    public void unfreezeAccount(String accountNumber) {
        account(accountNumber).unfreeze();
    }

    /** Closes an empty account. Standing orders that use it are cancelled. */
    public void closeAccount(String accountNumber) {
        account(accountNumber).close();
        for (StandingOrder order : standingOrders) {
            if (order.isActive() && (order.getFromAccount().equals(accountNumber)
                    || order.getToAccount().equals(accountNumber))) {
                order.cancel();
            }
        }
    }

    public void setOverdraftLimit(String accountNumber, BigDecimal limit) {
        currentAccount(accountNumber).setOverdraftLimit(limit);
    }

    public void setDailyWithdrawalLimit(String accountNumber, BigDecimal limit) {
        currentAccount(accountNumber).setDailyWithdrawalLimit(limit);
    }

    private CurrentAccount currentAccount(String accountNumber) {
        if (account(accountNumber) instanceof CurrentAccount current) {
            return current;
        }
        throw new ValidationException("Account " + accountNumber + " is not a current account.");
    }

    // ---------- Standing orders ----------

    public List<StandingOrder> standingOrders() {
        return Collections.unmodifiableList(standingOrders);
    }

    public StandingOrder addStandingOrder(String fromAccount, String toAccount, BigDecimal amount, String reference,
                                          Frequency frequency, LocalDate firstDue) {
        if (fromAccount.equals(toAccount)) {
            throw new ValidationException("Choose two different accounts.");
        }
        Account from = account(fromAccount);
        Account to = account(toAccount);
        if (from.getStatus() != AccountStatus.ACTIVE || to.getStatus() != AccountStatus.ACTIVE) {
            throw new ValidationException("Both accounts must be active.");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new ValidationException("The amount must be greater than zero.");
        }
        if (frequency == null || firstDue == null) {
            throw new ValidationException("Choose how often and when the first payment is due.");
        }
        if (firstDue.isBefore(today())) {
            throw new ValidationException("The first payment date cannot be in the past.");
        }
        StandingOrder order = new StandingOrder(nextStandingOrderId++, fromAccount, toAccount, amount, reference,
                frequency, firstDue);
        standingOrders.add(order);
        return order;
    }

    public void cancelStandingOrder(int id) {
        standingOrders.stream().filter(o -> o.getId() == id).findFirst()
                .orElseThrow(() -> new NotFoundException("No standing order " + id + ".")).cancel();
    }

    /** The result of paying the standing orders that are due. */
    public record StandingOrderRun(int paid, int missed) {
    }

    /** Pays every standing order that is due on or before today. A failed payment is recorded as missed. */
    public StandingOrderRun runStandingOrders() {
        int paid = 0;
        int missed = 0;
        LocalDate today = today();
        for (StandingOrder order : standingOrders) {
            int guard = 0;
            while (order.isDueOn(today) && guard++ < 1000) {
                try {
                    transferOn(order.getFromAccount(), order.getToAccount(), order.getAmount(),
                            "Standing order " + order.getId()
                                    + (order.getReference().isEmpty() ? "" : ": " + order.getReference()),
                            order.getNextDue());
                    order.recordPaid();
                    paid++;
                } catch (BankException e) {
                    order.recordMissed(e.getMessage());
                    missed++;
                }
            }
        }
        return new StandingOrderRun(paid, missed);
    }

    /** The result of the end-of-day run. */
    public record EndOfDay(int standingOrdersPaid, int standingOrdersMissed, int entriesPosted) {
    }

    /** Pays due standing orders, then posts interest and fees. */
    public EndOfDay endOfDay() {
        StandingOrderRun run = runStandingOrders();
        int posted = processPeriodEnd();
        return new EndOfDay(run.paid(), run.missed(), posted);
    }

    // ---------- Audit trail ----------

    /** Records who did what. Called by the application after each successful action. */
    public void audit(String user, String action) {
        auditLog.add(new AuditEntry(LocalDateTime.now(clock), user, action));
    }

    public List<AuditEntry> auditLog() {
        return Collections.unmodifiableList(auditLog);
    }

    // ---------- Reports ----------

    public BigDecimal totalHoldings() {
        BigDecimal total = Money.ZERO;
        for (Customer customer : customers) {
            total = total.add(customer.totalBalance());
        }
        return total;
    }

    public int accountCount() {
        int count = 0;
        for (Customer customer : customers) {
            count += customer.accounts().size();
        }
        return count;
    }

    // ---------- Validation helpers ----------

    private void validatePerson(String firstName, String surname, LocalDate dateOfBirth) {
        requireText(firstName, "First name");
        requireText(surname, "Surname");
        if (dateOfBirth == null) {
            throw new ValidationException("Date of birth is required.");
        }
        if (!dateOfBirth.isBefore(today())) {
            throw new ValidationException("Date of birth must be in the past.");
        }
        if (dateOfBirth.isBefore(today().minusYears(120))) {
            throw new ValidationException("Date of birth is not plausible.");
        }
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required.");
        }
        return value.trim();
    }
}
