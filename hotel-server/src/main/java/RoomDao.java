import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class RoomDao {

    public List<Room> getAllRooms() throws Exception {
        List<Room> rooms = new ArrayList<>();

        String sql = "SELECT id, room_number, type, capacity, price FROM rooms ORDER BY room_number";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                rooms.add(mapRoom(resultSet));
            }
        }

        return rooms;
    }

    public List<Room> getAvailableRooms(LocalDate from, LocalDate to) throws Exception {
        List<Room> rooms = new ArrayList<>();

        String sql =
                "SELECT r.id, r.room_number, r.type, r.capacity, r.price " +
                        "FROM rooms r " +
                        "WHERE r.id NOT IN ( " +
                        "    SELECT reservation.room_id " +
                        "    FROM reservations reservation " +
                        "    WHERE reservation.status IN ('PENDING', 'CONFIRMED') " +
                        "    AND reservation.date_from < ? " +
                        "    AND reservation.date_to > ? " +
                        ") " +
                        "ORDER BY r.room_number";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setDate(1, java.sql.Date.valueOf(to));
            statement.setDate(2, java.sql.Date.valueOf(from));

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rooms.add(mapRoom(resultSet));
                }
            }
        }

        return rooms;
    }

    public Room getRoomById(int roomId) throws Exception {
        String sql = "SELECT id, room_number, type, capacity, price FROM rooms WHERE id = ?";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, roomId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapRoom(resultSet);
                }
            }
        }

        return null;
    }

    private Room mapRoom(ResultSet resultSet) throws Exception {
        return new Room(
                resultSet.getInt("id"),
                resultSet.getString("room_number"),
                RoomType.valueOf(resultSet.getString("type")),
                resultSet.getInt("capacity"),
                resultSet.getDouble("price")
        );
    }
}