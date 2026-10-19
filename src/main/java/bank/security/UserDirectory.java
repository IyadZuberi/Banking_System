package bank.security;

import bank.model.ValidationException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** The list of staff logins, with registration and sign-in. */
public class UserDirectory {

    public static final int MIN_PASSWORD_LENGTH = 8;

    private final List<AppUser> users = new ArrayList<>();

    public boolean isEmpty() {
        return users.isEmpty();
    }

    public List<AppUser> users() {
        return Collections.unmodifiableList(users);
    }

    public AppUser create(String username, char[] password, Role role) {
        String name = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (name.length() < 3) {
            throw new ValidationException("The username must be at least 3 characters.");
        }
        if (find(name).isPresent()) {
            throw new ValidationException("That username is already taken.");
        }
        if (password == null || password.length < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("The password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash(password, salt, PasswordHasher.ITERATIONS);
        AppUser user = new AppUser(name, salt, hash, PasswordHasher.ITERATIONS, role);
        users.add(user);
        return user;
    }

    public Optional<AppUser> authenticate(String username, char[] password) {
        if (username == null || password == null) {
            return Optional.empty();
        }
        Optional<AppUser> user = find(username.trim().toLowerCase(Locale.ROOT));
        if (user.isPresent() && user.get().passwordMatches(password)) {
            return user;
        }
        return Optional.empty();
    }

    private Optional<AppUser> find(String name) {
        return users.stream().filter(u -> u.getUsername().equals(name)).findFirst();
    }
}
