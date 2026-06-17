import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;

final class TestDatabase {

    private static final String URL =
            "jdbc:h2:mem:hotel-tests;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";

    private TestDatabase() {
    }

    static void initialize() {
        System.setProperty("hotel.db.url", URL);
        DatabaseManager.initDatabase();
    }

    static void reset() throws Exception {
        initialize();

        try (Connection connection = DatabaseManager.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM reservations");
            statement.executeUpdate("DELETE FROM clients");
        }
    }

    static Client createClient(String email) throws Exception {
        return new ClientDao().registerClient("Test Client", email, "secret");
    }

    static int roomId(String roomNumber) throws Exception {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id FROM rooms WHERE room_number = ?")) {
            statement.setString(1, roomNumber);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new IllegalArgumentException("Unknown test room " + roomNumber);
                }
                return resultSet.getInt(1);
            }
        }
    }

    static int insertReservation(
            int clientId,
            int roomId,
            LocalDate from,
            LocalDate to,
            ReservationStatus status
    ) throws Exception {
        String sql =
                "INSERT INTO reservations (client_id, room_id, date_from, date_to, status) " +
                        "VALUES (?, ?, ?, ?, ?)";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, clientId);
            statement.setInt(2, roomId);
            statement.setDate(3, java.sql.Date.valueOf(from));
            statement.setDate(4, java.sql.Date.valueOf(to));
            statement.setString(5, status.name());
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    static int count(String sql, Object... parameters) throws Exception {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                statement.setObject(i + 1, parameters[i]);
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    static ReservationStatus reservationStatus(int reservationId) throws Exception {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT status FROM reservations WHERE id = ?")) {
            statement.setInt(1, reservationId);

            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return ReservationStatus.valueOf(resultSet.getString(1));
            }
        }
    }

    static String clientName(int clientId) throws Exception {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT name FROM clients WHERE id = ?")) {
            statement.setInt(1, clientId);

            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getString(1);
            }
        }
    }

    static LocalDate reservationDateFrom(int reservationId) throws Exception {
        return reservationDate(reservationId, "date_from");
    }

    static LocalDate reservationDateTo(int reservationId) throws Exception {
        return reservationDate(reservationId, "date_to");
    }

    static int reservationClientId(int reservationId) throws Exception {
        return reservationInt(reservationId, "client_id");
    }

    static int reservationRoomId(int reservationId) throws Exception {
        return reservationInt(reservationId, "room_id");
    }

    private static LocalDate reservationDate(int reservationId, String column) throws Exception {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT " + column + " FROM reservations WHERE id = ?")) {
            statement.setInt(1, reservationId);

            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getDate(1).toLocalDate();
            }
        }
    }

    private static int reservationInt(int reservationId, String column) throws Exception {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT " + column + " FROM reservations WHERE id = ?")) {
            statement.setInt(1, reservationId);

            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    static String passwordHash(String email) throws Exception {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT password_hash FROM clients WHERE email = ?")) {
            statement.setString(1, email);

            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getString(1);
            }
        }
    }
}
