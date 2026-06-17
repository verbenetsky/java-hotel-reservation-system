import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.time.LocalDate;
import java.util.List;
import java.util.Scanner;

public class HotelClient {

    private static final String RMI_HOST = System.getProperty("hotel.rmi.host", "localhost");
    private static final int RMI_PORT = Integer.getInteger("hotel.rmi.port", 1099);

    private static HotelService hotelService;
    private static final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {
        try {
            Registry registry = LocateRegistry.getRegistry(RMI_HOST, RMI_PORT);
            hotelService = (HotelService) registry.lookup("HotelService");

            System.out.println("Connected to the RMI server.");
            mainMenu();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void mainMenu() {
        while (true) {
            System.out.println("\n=== HOTEL RESERVATION SYSTEM ===");
            System.out.println("1. Client login");
            System.out.println("2. Client registration");
            System.out.println("3. Admin login");
            System.out.println("0. Exit");
            System.out.print("Choose option: ");

            int option = readInt();

            try {
                switch (option) {
                    case 1:
                        clientLogin();
                        break;
                    case 2:
                        clientRegistration();
                        break;
                    case 3:
                        adminLogin();
                        break;
                    case 0:
                        System.out.println("Program closed.");
                        return;
                    default:
                        System.out.println("Wrong option.");
                }
            } catch (Exception e) {
                System.out.println("Error: " + getErrorMessage(e));
            }
        }
    }

    private static void clientLogin() throws Exception {
        System.out.println("\n=== CLIENT LOGIN ===");
        String email = readText("Email: ");
        String password = readText("Password: ");

        Client client = hotelService.loginClient(email, password);
        System.out.println("Logged in as: " + client);
        clientPanel(client);
    }

    private static void clientRegistration() throws Exception {
        System.out.println("\n=== CLIENT REGISTRATION ===");
        String name = readText("Name: ");
        String email = readText("Email: ");
        String password = readText("Password: ");

        Client client = hotelService.registerClient(name, email, password);
        System.out.println("Registered and logged in as: " + client);
        clientPanel(client);
    }

    private static void adminLogin() throws Exception {
        System.out.println("\n=== ADMIN LOGIN ===");
        String login = readText("Login: ");
        String password = readText("Password: ");

        if (!hotelService.verifyAdmin(login, password)) {
            System.out.println("Invalid admin credentials.");
            return;
        }

        System.out.println("Logged in as admin.");
        adminPanel();
    }

    private static void clientPanel(Client client) {
        while (true) {
            System.out.println("\n=== CLIENT PANEL: " + client.getEmail() + " ===");
            System.out.println("1. Show all rooms");
            System.out.println("2. Check available rooms");
            System.out.println("3. Make reservation request");
            System.out.println("4. Show my reservations");
            System.out.println("5. Cancel reservation");
            System.out.println("0. Logout");
            System.out.print("Choose option: ");

            int option = readInt();

            try {
                switch (option) {
                    case 1:
                        showAllRooms();
                        break;
                    case 2:
                        showAvailableRooms();
                        break;
                    case 3:
                        makeReservationRequest(client);
                        break;
                    case 4:
                        showMyReservations(client);
                        break;
                    case 5:
                        cancelReservation(client);
                        break;
                    case 0:
                        return;
                    default:
                        System.out.println("Wrong option.");
                }
            } catch (Exception e) {
                System.out.println("Error: " + getErrorMessage(e));
            }
        }
    }

    private static void adminPanel() {
        while (true) {
            System.out.println("\n=== ADMIN PANEL ===");
            System.out.println("1. Show pending reservations");
            System.out.println("2. Confirm reservation");
            System.out.println("3. Reject reservation");
            System.out.println("0. Logout");
            System.out.print("Choose option: ");

            int option = readInt();

            try {
                switch (option) {
                    case 1:
                        showPendingReservations();
                        break;
                    case 2:
                        confirmReservation();
                        break;
                    case 3:
                        rejectReservation();
                        break;
                    case 0:
                        return;
                    default:
                        System.out.println("Wrong option.");
                }
            } catch (Exception e) {
                System.out.println("Error: " + getErrorMessage(e));
            }
        }
    }

    private static void showAllRooms() throws Exception {
        System.out.println("\n=== ALL ROOMS ===");
        printRooms(hotelService.getAllRooms());
    }

    private static void showAvailableRooms() throws Exception {
        DateRange dateRange = readDateRange();

        System.out.println("\n=== AVAILABLE ROOMS ===");
        printRooms(hotelService.getAvailableRooms(dateRange.from, dateRange.to));
    }

    private static void makeReservationRequest(Client client) throws Exception {
        DateRange dateRange = readDateRange();
        List<Room> availableRooms = hotelService.getAvailableRooms(dateRange.from, dateRange.to);

        System.out.println("\n=== AVAILABLE ROOMS ===");
        printRooms(availableRooms);

        if (availableRooms.isEmpty()) {
            return;
        }

        System.out.print("Enter room ID to reserve: ");
        int roomId = readInt();

        if (!containsRoomId(availableRooms, roomId)) {
            System.out.println("This room is not available for the selected dates.");
            return;
        }

        boolean created = hotelService.makeReservation(client.getId(), roomId, dateRange.from, dateRange.to);

        if (created) {
            System.out.println("Reservation request created. Status: PENDING.");
            System.out.println("Admin must confirm or reject it.");
        } else {
            System.out.println("Reservation was not created. Room is not available.");
        }
    }

    private static void showMyReservations(Client client) throws Exception {
        System.out.println("\n=== MY RESERVATIONS ===");
        printReservations(hotelService.getClientsReservations(client.getId()));
    }

    private static void cancelReservation(Client client) throws Exception {
        List<Reservation> reservations = hotelService.getClientsReservations(client.getId());

        System.out.println("\n=== MY RESERVATIONS ===");
        printReservations(reservations);

        if (reservations.isEmpty()) {
            return;
        }

        System.out.print("Enter reservation ID to cancel: ");
        int reservationId = readInt();

        if (!containsReservationId(reservations, reservationId)) {
            System.out.println("This reservation does not belong to the logged-in client.");
            return;
        }

        boolean cancelled = hotelService.cancelReservation(reservationId);

        if (cancelled) {
            System.out.println("Reservation cancelled.");
        } else {
            System.out.println("Reservation was not cancelled.");
        }
    }

    private static void showPendingReservations() throws Exception {
        System.out.println("\n=== PENDING RESERVATIONS ===");
        printReservations(hotelService.getPendingReservations());
    }

    private static void confirmReservation() throws Exception {
        List<Reservation> reservations = hotelService.getPendingReservations();

        System.out.println("\n=== PENDING RESERVATIONS ===");
        printReservations(reservations);

        if (reservations.isEmpty()) {
            return;
        }

        System.out.print("Enter reservation ID to confirm: ");
        int reservationId = readInt();

        if (!containsReservationId(reservations, reservationId)) {
            System.out.println("Reservation is not pending.");
            return;
        }

        boolean confirmed = hotelService.confirmReservation(reservationId);
        System.out.println(confirmed ? "Reservation confirmed." : "Reservation was not confirmed.");
    }

    private static void rejectReservation() throws Exception {
        List<Reservation> reservations = hotelService.getPendingReservations();

        System.out.println("\n=== PENDING RESERVATIONS ===");
        printReservations(reservations);

        if (reservations.isEmpty()) {
            return;
        }

        System.out.print("Enter reservation ID to reject: ");
        int reservationId = readInt();

        if (!containsReservationId(reservations, reservationId)) {
            System.out.println("Reservation is not pending.");
            return;
        }

        boolean rejected = hotelService.rejectReservation(reservationId);
        System.out.println(rejected ? "Reservation rejected." : "Reservation was not rejected.");
    }

    private static DateRange readDateRange() {
        while (true) {
            LocalDate from = readDate("Enter date from yyyy-mm-dd: ");
            LocalDate to = readDate("Enter date to yyyy-mm-dd: ");

            if (from.isBefore(LocalDate.now())) {
                System.out.println("Date from cannot be in the past.");
                continue;
            }

            if (from.isBefore(to)) {
                return new DateRange(from, to);
            }

            System.out.println("Date from must be earlier than date to.");
        }
    }

    private static LocalDate readDate(String message) {
        while (true) {
            try {
                System.out.print(message);
                return LocalDate.parse(scanner.nextLine().trim());
            } catch (Exception e) {
                System.out.println("Wrong date format. Example: 2026-06-10");
            }
        }
    }

    private static int readInt() {
        while (true) {
            try {
                String value = scanner.nextLine().trim();
                return Integer.parseInt(value);
            } catch (Exception e) {
                System.out.print("Enter number: ");
            }
        }
    }

    private static String readText(String message) {
        while (true) {
            System.out.print(message);
            String value = scanner.nextLine().trim();

            if (!value.isEmpty()) {
                return value;
            }

            System.out.println("Value cannot be empty.");
        }
    }

    private static boolean containsRoomId(List<Room> rooms, int roomId) {
        for (Room room : rooms) {
            if (room.getId() == roomId) {
                return true;
            }
        }

        return false;
    }

    private static boolean containsReservationId(List<Reservation> reservations, int reservationId) {
        for (Reservation reservation : reservations) {
            if (reservation.getId() == reservationId) {
                return true;
            }
        }

        return false;
    }

    private static void printRooms(List<Room> rooms) {
        if (rooms == null || rooms.isEmpty()) {
            System.out.println("No rooms.");
            return;
        }

        for (Room room : rooms) {
            System.out.println(room);
        }
    }

    private static void printReservations(List<Reservation> reservations) {
        if (reservations == null || reservations.isEmpty()) {
            System.out.println("No reservations.");
            return;
        }

        for (Reservation reservation : reservations) {
            System.out.println(reservation);
        }
    }

    private static String getErrorMessage(Exception e) {
        if (e.getCause() != null && e.getCause().getMessage() != null) {
            return e.getCause().getMessage();
        }

        if (e.getMessage() != null) {
            return e.getMessage();
        }

        return e.getClass().getSimpleName();
    }

    private static class DateRange {
        private final LocalDate from;
        private final LocalDate to;

        private DateRange(LocalDate from, LocalDate to) {
            this.from = from;
            this.to = to;
        }
    }
}
