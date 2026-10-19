package bank.model;

/** A bank branch, identified by its sort code. */
public class Branch {

    private String sortCode;
    private String name;
    private String manager;
    private String openingHours;
    private Address address;

    protected Branch() {
        // for JSON
    }

    public Branch(String sortCode, String name, String manager, String openingHours, Address address) {
        this.sortCode = sortCode;
        this.name = name;
        this.manager = manager;
        this.openingHours = openingHours;
        this.address = address;
    }

    public String getSortCode() {
        return sortCode;
    }

    public String getName() {
        return name;
    }

    public String getManager() {
        return manager;
    }

    public String getOpeningHours() {
        return openingHours;
    }

    public Address getAddress() {
        return address;
    }

    public void update(String name, String manager, String openingHours, Address address) {
        this.name = name;
        this.manager = manager;
        this.openingHours = openingHours;
        this.address = address;
    }

    @Override
    public String toString() {
        return sortCode + "  " + name;
    }
}
