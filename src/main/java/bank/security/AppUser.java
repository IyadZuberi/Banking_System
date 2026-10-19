package bank.security;

/** A staff login. Only the salted hash of the password is kept. */
public class AppUser {

    private String username;
    private String salt;
    private String hash;
    private int iterations;
    private Role role;

    protected AppUser() {
        // for JSON
    }

    AppUser(String username, String salt, String hash, int iterations, Role role) {
        this.username = username;
        this.salt = salt;
        this.hash = hash;
        this.iterations = iterations;
        this.role = role;
    }

    public String getUsername() {
        return username;
    }

    public Role getRole() {
        return role;
    }

    boolean passwordMatches(char[] password) {
        return PasswordHasher.matches(password, salt, iterations, hash);
    }

    @Override
    public String toString() {
        return username + " (" + role + ")";
    }
}
