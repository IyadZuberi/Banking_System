package bank.model;

/** A postal address. */
public record Address(String line1, String line2, String town, String postCode, String country) {

    public static Address empty() {
        return new Address("", "", "", "", "");
    }

    /** One-line form, skipping blank parts. */
    public String oneLine() {
        StringBuilder out = new StringBuilder();
        for (String part : new String[] {line1, line2, town, postCode, country}) {
            if (part != null && !part.isBlank()) {
                if (out.length() > 0) {
                    out.append(", ");
                }
                out.append(part.trim());
            }
        }
        return out.toString();
    }
}
