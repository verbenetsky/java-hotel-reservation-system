import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClientDaoTest {

    private ClientDao clientDao;

    @BeforeEach
    void setUp() throws Exception {
        TestDatabase.reset();
        clientDao = new ClientDao();
    }

    @Test
    void registersClientAndReturnsGeneratedIdentity() throws Exception {
        Client client = clientDao.registerClient("Alice", "alice@example.com", "secret");

        assertNotNull(client);
        assertEquals("Alice", TestDatabase.clientName(client.getId()));
        assertEquals("alice@example.com", client.getEmail());
        assertEquals(1, TestDatabase.count(
                "SELECT COUNT(*) FROM clients WHERE id = ?",
                client.getId()
        ));
    }

    @Test
    void storesPasswordAsHashRatherThanPlainText() throws Exception {
        clientDao.registerClient("Alice", "alice@example.com", "secret");

        String storedPassword = TestDatabase.passwordHash("alice@example.com");
        assertNotEquals("secret", storedPassword);
        assertEquals(44, storedPassword.length());
    }

    @Test
    void logsInWithCorrectPassword() throws Exception {
        Client registered = clientDao.registerClient("Alice", "alice@example.com", "secret");

        Client loggedIn = clientDao.loginClient("alice@example.com", "secret");

        assertNotNull(loggedIn);
        assertEquals(registered.getId(), loggedIn.getId());
        assertEquals("Alice", TestDatabase.clientName(loggedIn.getId()));
    }

    @Test
    void rejectsWrongPassword() throws Exception {
        clientDao.registerClient("Alice", "alice@example.com", "secret");

        assertNull(clientDao.loginClient("alice@example.com", "wrong"));
    }

    @Test
    void returnsNullForUnknownEmail() throws Exception {
        assertNull(clientDao.loginClient("missing@example.com", "secret"));
    }

    @Test
    void duplicateEmailIsRejectedAndOriginalCredentialsStillWork() throws Exception {
        Client original = clientDao.registerClient("Alice", "same@example.com", "first");

        assertThrows(
                Exception.class,
                () -> clientDao.registerClient("Bob", "same@example.com", "second")
        );

        assertEquals(1, TestDatabase.count(
                "SELECT COUNT(*) FROM clients WHERE email = 'same@example.com'"
        ));
        assertEquals(original.getId(), clientDao.loginClient("same@example.com", "first").getId());
        assertNull(clientDao.loginClient("same@example.com", "second"));
    }
}
