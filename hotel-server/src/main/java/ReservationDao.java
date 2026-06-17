import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ReservationDao {

    // zwraca wsyztkie rezerwacje ktore koliduja z podanym terminem
    public boolean isRoomAvailable(int roomId, LocalDate from, LocalDate to) throws Exception {
        String sql =
                "SELECT COUNT(*) " +
                        "FROM reservations " +
                        "WHERE room_id = ? " +
                        "AND status IN ('PENDING', 'CONFIRMED') " +
                        "AND date_from < ? " +
                        "AND date_to > ?";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, roomId);
            statement.setDate(2, java.sql.Date.valueOf(to));
            statement.setDate(3, java.sql.Date.valueOf(from));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt(1) == 0;
                }
            }
        }

        return false;
    }

    public void createReservation(int clientId, int roomId, LocalDate from, LocalDate to) throws Exception {
        String sql =
                "INSERT INTO reservations (client_id, room_id, date_from, date_to, status) " +
                        "VALUES (?, ?, ?, ?, 'PENDING')";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, clientId);
            statement.setInt(2, roomId);
            statement.setDate(3, java.sql.Date.valueOf(from));
            statement.setDate(4, java.sql.Date.valueOf(to));

            statement.executeUpdate();
        }
    }

    public List<Reservation> getClientsReservations(int clientId) throws Exception {
        List<Reservation> reservations = new ArrayList<>();

        String sql =
                "SELECT id, client_id, room_id, date_from, date_to, status " +
                        "FROM reservations " +
                        "WHERE client_id = ? " +
                        "ORDER BY date_from";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, clientId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    reservations.add(mapReservation(resultSet));
                }
            }
        }

        return reservations;
    }

    public List<Reservation> getPendingReservations() throws Exception {
        List<Reservation> reservations = new ArrayList<>();

        String sql =
                "SELECT id, client_id, room_id, date_from, date_to, status " +
                        "FROM reservations " +
                        "WHERE status = 'PENDING' " +
                        "ORDER BY date_from";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                reservations.add(mapReservation(resultSet));
            }
        }

        return reservations;
    }

    public boolean confirmReservation(int reservationId) throws Exception {
        String sql =
                "UPDATE reservations " +
                        "SET status = 'CONFIRMED' " +
                        "WHERE id = ? " +
                        "AND status = 'PENDING'";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, reservationId);

            int updatedRows = statement.executeUpdate();
            return updatedRows > 0;
        }
    }

    public boolean rejectReservation(int reservationId) throws Exception {
        String sql =
                "UPDATE reservations " +
                        "SET status = 'REJECTED' " +
                        "WHERE id = ? " +
                        "AND status = 'PENDING'";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, reservationId);

            int updatedRows = statement.executeUpdate();
            return updatedRows > 0;
        }
    }

    public boolean cancelReservation(int reservationId) throws Exception {
        String sql =
                "UPDATE reservations " +
                        "SET status = 'CANCELLED' " +
                        "WHERE id = ? " +
                        "AND status IN ('PENDING', 'CONFIRMED')";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, reservationId);

            int updatedRows = statement.executeUpdate();
            return updatedRows > 0;
        }
    }

    private Reservation mapReservation(ResultSet resultSet) throws Exception {
        return new Reservation(
                resultSet.getInt("id"),
                resultSet.getDate("date_from").toLocalDate(),
                resultSet.getDate("date_to").toLocalDate(),
                ReservationStatus.valueOf(resultSet.getString("status")),
                resultSet.getInt("client_id"),
                resultSet.getInt("room_id")
                );
    }
}
