import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Base64;

public class ClientDao {

    public Client registerClient(String name, String email, String password) throws Exception {
        try (Connection connection = DatabaseManager.getConnection()) { // otwieranie polaczenia z baza, po zakonczeniu metody polaczenie samo sie zamknie
            ClientRow existingClient = getClientByEmail(connection, email);

            if (existingClient == null) {
                return insertClient(connection, name, email, hashPassword(password));
            }


            throw new Exception("Client with this email already exists. Please log in.");
        }
    }

    public Client loginClient(String email, String password) throws Exception {
        try (Connection connection = DatabaseManager.getConnection()) {
            ClientRow client = getClientByEmail(connection, email);

            if (client == null || !client.passwordHash.equals(hashPassword(password))) {
                return null;
            }

            return new Client(client.id, client.name, client.email);
        }
    }

    private ClientRow getClientByEmail(Connection connection, String email) throws Exception {
        String sql = "SELECT id, name, email, password_hash FROM clients WHERE email = ?";

        try (PreparedStatement statement = connection.prepareStatement(sql)) { // tworzy zapytanie sql do wykonania
            statement.setString(1, email); // ustawia na ? wartosc z email

            try (ResultSet resultSet = statement.executeQuery()) { // uruchomienie zapytania sql
                if (resultSet.next()) { // resultSet.next() proboje przejsc do pierwzego wyniku z zapytania sql
                    return new ClientRow(
                            resultSet.getInt("id"),
                            resultSet.getString("name"),
                            resultSet.getString("email"),
                            resultSet.getString("password_hash")
                    );
                }
            }
        }
        return null;
    }

    private Client insertClient(Connection connection, String name, String email, String passwordHash) throws Exception {
        String sql = "INSERT INTO clients (name, email, password_hash) VALUES (?, ?, ?)";

        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, email);
            statement.setString(3, passwordHash);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    return new Client(id, name, email);
                }
            }
        }

        throw new Exception("Could not register client.");
    }

//    private void updatePassword(Connection connection, int clientId, String passwordHash) throws Exception {
//        String sql = "UPDATE clients SET password_hash = ? WHERE id = ?";
//
//        try (PreparedStatement statement = connection.prepareStatement(sql)) {
//            statement.setString(1, passwordHash);
//            statement.setInt(2, clientId);
//            statement.executeUpdate();
//        }
//    }

    private String hashPassword(String password) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(password.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(hash);
    }

    private static class ClientRow { // instancja znalezionego usera z bazy
        private final int id;
        private final String name;
        private final String email;
        private final String passwordHash;

        private ClientRow(int id, String name, String email, String passwordHash) {
            this.id = id;
            this.name = name;
            this.email = email;
            this.passwordHash = passwordHash;
        }
    }
}
