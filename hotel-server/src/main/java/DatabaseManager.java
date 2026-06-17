import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {

    private static final String URL = System.getProperty("hotel.db.url", "jdbc:h2:file:./hotel-db");
    private static final String USER = "sa";
    private static final String PASSWORD = "";

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    public static void initDatabase() {
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement();
        ) {

            statement.execute(
                    "CREATE TABLE IF NOT EXISTS rooms (" +
                            "id INT AUTO_INCREMENT PRIMARY KEY, " +
                            "room_number VARCHAR(20) NOT NULL, " +
                            "type VARCHAR(50) NOT NULL, " +
                            "capacity INT NOT NULL, " +
                            "price DOUBLE NOT NULL" +
                            ")"
            );

            statement.execute(
                    "CREATE TABLE IF NOT EXISTS clients (" +
                            "id INT AUTO_INCREMENT PRIMARY KEY, " +
                            "name VARCHAR(100) NOT NULL, " +
                            "email VARCHAR(100) NOT NULL UNIQUE, " +
                            "password_hash VARCHAR(100) NOT NULL" +
                            ")"
            );

            statement.execute("ALTER TABLE clients ADD COLUMN IF NOT EXISTS password_hash VARCHAR(100)");

            statement.execute(
                    "CREATE TABLE IF NOT EXISTS reservations (" +
                            "id INT AUTO_INCREMENT PRIMARY KEY, " +
                            "client_id INT NOT NULL, " +
                            "room_id INT NOT NULL, " +
                            "date_from DATE NOT NULL, " +
                            "date_to DATE NOT NULL, " +
                            "status VARCHAR(20) NOT NULL, " +
                            "FOREIGN KEY (client_id) REFERENCES clients(id), " +
                            "FOREIGN KEY (room_id) REFERENCES rooms(id)" +
                            ")"
            );

            insertExampleRooms(statement);

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private static void insertExampleRooms(Statement statement) throws SQLException {
        String[][] rooms = {
                {"101", "SINGLE", "1", "150.0"},
                {"102", "SINGLE", "1", "155.0"},
                {"103", "SINGLE", "1", "160.0"},
                {"104", "SINGLE", "1", "165.0"},
                {"105", "SINGLE", "1", "170.0"},

                {"106", "DOUBLE", "2", "230.0"},
                {"107", "DOUBLE", "2", "240.0"},
                {"108", "DOUBLE", "2", "250.0"},
                {"109", "DOUBLE", "2", "260.0"},
                {"110", "DOUBLE", "2", "270.0"},

                {"111", "TWIN", "2", "220.0"},
                {"112", "TWIN", "2", "230.0"},
                {"113", "TWIN", "2", "240.0"},
                {"114", "TWIN", "2", "250.0"},
                {"115", "TWIN", "2", "260.0"},

                {"201", "TRIPLE", "3", "320.0"},
                {"202", "TRIPLE", "3", "330.0"},
                {"203", "TRIPLE", "3", "340.0"},
                {"204", "TRIPLE", "3", "350.0"},
                {"205", "TRIPLE", "3", "360.0"},

                {"206", "FAMILY", "4", "420.0"},
                {"207", "FAMILY", "4", "440.0"},
                {"208", "FAMILY", "4", "460.0"},
                {"209", "FAMILY", "4", "480.0"},
                {"210", "FAMILY", "4", "500.0"},

                {"211", "STUDIO", "2", "300.0"},
                {"212", "STUDIO", "2", "315.0"},
                {"213", "STUDIO", "2", "330.0"},
                {"214", "STUDIO", "2", "345.0"},
                {"215", "STUDIO", "2", "360.0"},

                {"301", "APARTMENT", "4", "600.0"},
                {"302", "APARTMENT", "4", "630.0"},
                {"303", "APARTMENT", "4", "660.0"},
                {"304", "APARTMENT", "4", "690.0"},
                {"305", "APARTMENT", "4", "720.0"},

                {"306", "DELUXE", "2", "450.0"},
                {"307", "DELUXE", "2", "470.0"},
                {"308", "DELUXE", "2", "490.0"},
                {"309", "DELUXE", "2", "510.0"},
                {"310", "DELUXE", "2", "530.0"},

                {"311", "SUITE", "4", "800.0"},
                {"312", "SUITE", "4", "850.0"},
                {"313", "SUITE", "4", "900.0"},
                {"314", "SUITE", "4", "950.0"},
                {"315", "SUITE", "4", "1000.0"},

                {"401", "PRESIDENTIAL_SUITE", "6", "1500.0"},
                {"402", "PRESIDENTIAL_SUITE", "6", "1600.0"},
                {"403", "BUSINESS", "1", "350.0"},
                {"404", "BUSINESS", "1", "370.0"},
                {"405", "BUSINESS", "1", "390.0"}
        };

        // dodanie pokoi do tabeli sql
        for (String[] room : rooms) {
            String roomNumber = room[0];
            String type = room[1];
            int capacity = Integer.parseInt(room[2]);
            double price = Double.parseDouble(room[3]);

            statement.execute(
                    "INSERT INTO rooms (room_number, type, capacity, price) " +
                            "SELECT '" + roomNumber + "', '" + type + "', " + capacity + ", " + price + " " +
                            "WHERE NOT EXISTS (SELECT 1 FROM rooms WHERE room_number = '" + roomNumber + "')"
            );
        }
    }
}
