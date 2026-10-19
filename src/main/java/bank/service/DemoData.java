package bank.service;

import bank.model.AccountType;
import bank.model.Address;
import bank.model.Frequency;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static bank.model.Money.of;

/** Fictional branches, customers and activity, so a new installation has something to look at. */
public final class DemoData {

    private DemoData() {
    }

    /** Adds the demo data to an empty bank and brings every account up to date. */
    public static void populate(Bank bank) {
        at(bank, "2025-01-06");
        bank.addBranch("10-20-30", "London City", "R. Whitfield", "Mon-Fri 9:00-17:00",
                new Address("14 King Street", "", "London", "EC2V 8AA", "UK"));
        bank.addBranch("10-20-40", "Uxbridge", "S. Banerjee", "Mon-Sat 9:00-16:30",
                new Address("3 High Street", "", "Uxbridge", "UB8 1JT", "UK"));

        var amelia = bank.addCustomer("Amelia", "Hart", LocalDate.of(1988, 3, 14),
                new Address("22 Orchard Way", "", "London", "N1 9AB", "UK"));
        var ameliaCurrent = bank.openAccount(amelia.getId(), AccountType.CURRENT, "10-20-30", of("850"), false);
        bank.openAccount(amelia.getId(), AccountType.ISA, "10-20-30", of("2000"), false);
        var ameliaSavings = bank.openAccount(amelia.getId(), AccountType.SAVINGS, "10-20-30", of("5000"), false);

        var daniel = bank.addCustomer("Daniel", "Okafor", LocalDate.of(1992, 9, 2),
                new Address("7 Mill Lane", "Flat 2", "Uxbridge", "UB8 2PQ", "UK"));
        var danielCurrent = bank.openAccount(daniel.getId(), AccountType.CURRENT, "10-20-40", of("120"), false);
        bank.openAccount(daniel.getId(), AccountType.SAVINGS, "10-20-40", of("1500"), false);

        var priya = bank.addCustomer("Priya", "Nair", LocalDate.of(1979, 11, 23),
                new Address("91 Elm Road", "", "London", "SE5 4TT", "UK"));
        bank.openAccount(priya.getId(), AccountType.CURRENT, "10-20-30", of("2400"), true);
        var priyaSavings = bank.openAccount(priya.getId(), AccountType.SAVINGS, "10-20-30", of("8000"), false);

        var marcus = bank.addCustomer("Marcus", "Webb", LocalDate.of(2003, 5, 30),
                new Address("5 Station Road", "", "Uxbridge", "UB10 0AD", "UK"));
        bank.openAccount(marcus.getId(), AccountType.CURRENT, "10-20-40", of("60"), false);
        bank.openAccount(marcus.getId(), AccountType.ISA, "10-20-40", of("500"), false);

        bank.audit("demo", "Added 4 customers and opened their accounts");

        at(bank, "2025-01-20");
        bank.withdraw(priyaSavings.getAccountNumber(), of("750"));      // inside 90 days: fee and lower rate

        at(bank, "2025-02-03");
        bank.withdraw(ameliaCurrent.getAccountNumber(), of("200"));
        bank.withdraw(danielCurrent.getAccountNumber(), of("180"));     // overdrawn but within the limit

        at(bank, "2025-03-10");
        bank.deposit(ameliaCurrent.getAccountNumber(), of("1650.40"));
        bank.deposit(danielCurrent.getAccountNumber(), of("400"));

        bank.addStandingOrder(ameliaCurrent.getAccountNumber(), ameliaSavings.getAccountNumber(), of("50"),
                "Monthly saving", Frequency.MONTHLY, LocalDate.of(2025, 4, 1));
        bank.audit("demo", "Created a standing order from " + ameliaCurrent.getAccountNumber() + " to "
                + ameliaSavings.getAccountNumber());

        bank.useClock(Clock.systemDefaultZone());
        bank.endOfDay();
        bank.audit("demo", "Ran end-of-day processing");
    }

    private static void at(Bank bank, String date) {
        bank.useClock(Clock.fixed(LocalDate.parse(date).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault()));
    }
}
