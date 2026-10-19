# Banking System

[![Tests](https://github.com/IyadZuberi/Banking_System/actions/workflows/tests.yml/badge.svg)](https://github.com/IyadZuberi/Banking_System/actions/workflows/tests.yml)

A Java 17 desktop banking application with a modern Swing interface. Staff sign in, manage customers and branches, open **current**, **ISA** and **savings** accounts, move money, set up **standing orders**, freeze or close accounts and export statements. Each account type enforces its own rules, a daily run pays standing orders and posts interest and fees, and every action is written to an **audit trail**.

![Dashboard](docs/images/dashboard.png)

Built for a Year 2 object-oriented programming module, where the design grew step by step from a single address class to a full polymorphic account hierarchy.

## Features
- **Three account types** sharing one abstract `Account` class, each overriding only its own rules (polymorphism).
- **Exact money:** every amount is a `BigDecimal` rounded to pence, never a `double`.
- **Statements** with the running balance for every deposit, withdrawal, transfer, fee and interest payment, a type filter, a balance-history chart and **CSV export**.
- **Safe transfers:** both accounts are checked first, so a refused transfer can never lose money.
- **Standing orders:** weekly or monthly payments between accounts, posted on their due date. A failed payment is recorded as missed and the next one is still scheduled. Monthly orders keep their day of the month through short months.
- **Account administration:** freeze and unfreeze, close (only when empty), and per-account overdraft and daily cash limits for managers.
- **Daily cash limit:** current accounts cap cash withdrawals per day (transfers are not capped).
- **End-of-day run:** pays due standing orders, then posts monthly overdraft interest, yearly ISA interest and savings-period fees and interest, each exactly once.
- **Audit trail:** who did what and when, searchable in the app and saved with the data.
- **Staff sign-in** with salted PBKDF2 password hashes, and roles that decide who can manage branches, change limits, remove customers and run the end-of-day.
- **JSON persistence** with atomic saves, kept private to the user where the operating system allows.
- **62 automated tests** covering the account rules, bank operations, standing orders, persistence and security.

## Account rules
| | Current account | ISA | Savings account |
|---|---|---|---|
| Paying in | Unlimited | **£3,250 per calendar year** | Unlimited |
| Taking out | Overdraft (£100 by default); cash capped at **£500 a day** | Cannot be overdrawn | Cannot be overdrawn |
| Fees | **£25** when a withdrawal takes the balance beyond the overdraft | None | **£10** per withdrawal in the first 90 days (charged at the end of the saving period) |
| Interest | Charged monthly on any overdrawn balance | Paid once a year, at year end | Paid every 90 days; the rate is **cut by 0.49 points for good** after an early withdrawal |
| Limit per customer | 1 | 1 (age 18+) | 2 |

A frozen account refuses every deposit, withdrawal and transfer. A closed account stays on record but takes no further part.

## Screens
| Accounts, statement and balance history | Standing orders |
|---|---|
| ![Accounts](docs/images/accounts.png) | ![Standing orders](docs/images/standing-orders.png) |

| Customers | Audit trail |
|---|---|
| ![Customers](docs/images/customers.png) | ![Audit trail](docs/images/audit.png) |

## Run it
Requirements: JDK 17 or newer and Maven.

```
mvn package
java -jar target/banking-system.jar
```

On the first start you create the administrator account. Choose **File > Load demo data** to fill an empty bank with fictional branches, customers, a standing order and some history. Data lives in `~/.banking-system`; use `--data FOLDER` to keep it somewhere else.

## Run the tests
```
mvn test
```
The same command runs on GitHub for every push (see `.github/workflows/tests.yml`).

## How it is organised
```
src/main/java/bank/
  model/      Account, CurrentAccount, IsaAccount, SavingsAccount, Customer, Branch,
              StandingOrder, Transaction, AuditEntry, Money
  service/    Bank (every operation and rule), StatementFormatter, StatementExporter, DemoData
  store/      JsonStore (atomic JSON save and load)
  security/   Role, UserDirectory, PasswordHasher
  ui/         Swing screens and Java2D charts, with no business rules in them
src/test/java/bank/   unit tests, and the tool that renders the screenshots
```

Design choices worth a look:
- **Template method.** `Account` owns the bookkeeping (validate, post, record). Each subclass only fills in `checkDeposit`, `checkWithdraw`, `checkCashWithdrawal`, `afterWithdraw` and its period hooks. Adding a fourth account type means writing one class.
- **Business rules live in the model and `Bank`, not in the GUI.** The screens only call `Bank` and show the result or the error.
- **Testable time.** `Bank` takes a `Clock`, so tests (and the demo data) can say what "today" is.
- **Validation before mutation.** Transfers and opening deposits validate every step before changing any balance.
- **Charts without a library.** The bar and line charts are about 100 lines each of Java2D.

## Licence
MIT. See [LICENSE](LICENSE).
