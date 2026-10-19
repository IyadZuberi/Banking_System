package bank.security;

import bank.model.ValidationException;
import bank.store.JsonStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserDirectoryTest {

    @TempDir
    Path folder;

    @Test
    void correctPasswordSignsIn() {
        UserDirectory users = new UserDirectory();
        users.create("Manager1", "correct horse".toCharArray(), Role.MANAGER);
        var signedIn = users.authenticate("manager1", "correct horse".toCharArray());
        assertTrue(signedIn.isPresent());
        assertEquals(Role.MANAGER, signedIn.get().getRole());
    }

    @Test
    void wrongPasswordOrUnknownUserIsRejected() {
        UserDirectory users = new UserDirectory();
        users.create("teller1", "correct horse".toCharArray(), Role.TELLER);
        assertTrue(users.authenticate("teller1", "wrong horse!".toCharArray()).isEmpty());
        assertTrue(users.authenticate("nobody", "correct horse".toCharArray()).isEmpty());
        assertTrue(users.authenticate(null, null).isEmpty());
    }

    @Test
    void registrationRulesAreEnforced() {
        UserDirectory users = new UserDirectory();
        assertThrows(ValidationException.class, () -> users.create("ab", "long enough".toCharArray(), Role.TELLER));
        assertThrows(ValidationException.class, () -> users.create("abc", "short".toCharArray(), Role.TELLER));
        users.create("abc", "long enough".toCharArray(), Role.TELLER);
        assertThrows(ValidationException.class, () -> users.create("ABC", "long enough".toCharArray(), Role.TELLER));
    }

    @Test
    void passwordsAreStoredAsSaltedHashesOnly() throws Exception {
        UserDirectory users = new UserDirectory();
        users.create("admin1", "my secret pass".toCharArray(), Role.ADMIN);
        users.create("admin2", "my secret pass".toCharArray(), Role.ADMIN);
        Path file = folder.resolve("users.json");
        new JsonStore<>(file, UserDirectory.class).save(users);
        String json = Files.readString(file);
        assertFalse(json.contains("my secret pass"));
        assertTrue(json.contains("salt"));
        // same password, different salts: the stored hashes must differ
        String[] hashes = json.split("\"hash\" : \"");
        assertNotEquals(hashes[1].substring(0, 20), hashes[2].substring(0, 20));
    }

    @Test
    void usersStillSignInAfterReload() {
        UserDirectory users = new UserDirectory();
        users.create("teller9", "reload me please".toCharArray(), Role.TELLER);
        JsonStore<UserDirectory> store = new JsonStore<>(folder.resolve("users.json"), UserDirectory.class);
        store.save(users);
        UserDirectory loaded = store.load().orElseThrow();
        assertTrue(loaded.authenticate("teller9", "reload me please".toCharArray()).isPresent());
        assertTrue(loaded.authenticate("teller9", "reload me please!".toCharArray()).isEmpty());
    }

    @Test
    void rolesControlPrivileges() {
        assertTrue(Role.MANAGER.canManageBranches());
        assertTrue(Role.ADMIN.canRunPeriodEnd());
        assertFalse(Role.TELLER.canRemoveCustomers());
        assertFalse(Role.TELLER.canManageBranches());
    }
}
