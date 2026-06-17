import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.rmi.NoSuchObjectException;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotelServiceImplTest {

    private HotelServiceImpl service;
    private Client client;
    private int roomId;
    private LocalDate from;
    private LocalDate to;

    @BeforeEach
    void setUp() throws Exception {
        TestDatabase.reset();
        service = new HotelServiceImpl();
        client = TestDatabase.createClient("existing@example.com");
        roomId = TestDatabase.roomId("101");
        from = LocalDate.now().plusDays(30);
        to = from.plusDays(3);
    }

    @AfterEach
    void tearDown() throws NoSuchObjectException {
        UnicastRemoteObject.unexportObject(service, true);
    }

    static Stream<Arguments> invalidDateRanges() {
        LocalDate today = LocalDate.now();
        return Stream.of(
                Arguments.of(null, today.plusDays(1), "cannot be empty"),
                Arguments.of(today, null, "cannot be empty"),
                Arguments.of(today.minusDays(1), today.plusDays(1), "cannot be in the past"),
                Arguments.of(today.plusDays(1), today.plusDays(1), "must be earlier"),
                Arguments.of(today.plusDays(2), today.plusDays(1), "must be earlier")
        );
    }

    static Stream<Arguments> invalidRegistrationData() {
        return Stream.of(
                Arguments.of(null, "a@example.com", "secret", "name cannot be empty"),
                Arguments.of("   ", "a@example.com", "secret", "name cannot be empty"),
                Arguments.of("Alice", null, "secret", "email cannot be empty"),
                Arguments.of("Alice", "   ", "secret", "email cannot be empty"),
                Arguments.of("Alice", "not-an-email", "secret", "Invalid email"),
                Arguments.of("Alice", "a@example.com", null, "Password cannot be empty"),
                Arguments.of("Alice", "a@example.com", "   ", "Password cannot be empty")
        );
    }

    static Stream<Arguments> invalidLoginData() {
        return Stream.of(
                Arguments.of(null, "secret", "email cannot be empty"),
                Arguments.of("   ", "secret", "email cannot be empty"),
                Arguments.of("invalid", "secret", "Invalid email"),
                Arguments.of("a@example.com", null, "Password cannot be empty"),
                Arguments.of("a@example.com", "   ", "Password cannot be empty")
        );
    }

    @Test
    void returnsAllSeededRoomsInRoomNumberOrder() throws Exception {
        List<Room> rooms = service.getAllRooms();

        assertEquals(50, rooms.size());
        assertEquals(1, TestDatabase.count(
                "SELECT COUNT(*) FROM rooms " +
                        "WHERE id = ? AND room_number = '101' AND type = 'SINGLE' " +
                        "AND capacity = 1 AND price = 150.0",
                rooms.get(0).getId()
        ));
        assertEquals(
                TestDatabase.roomId("405"),
                rooms.get(49).getId()
        );
    }

    @Test
    void availableRoomsExcludePendingAndConfirmedOverlapsOnly() throws Exception {
        int pendingRoom = TestDatabase.roomId("101");
        int confirmedRoom = TestDatabase.roomId("102");
        int rejectedRoom = TestDatabase.roomId("103");
        int cancelledRoom = TestDatabase.roomId("104");
        TestDatabase.insertReservation(
                client.getId(), pendingRoom, from, to, ReservationStatus.PENDING
        );
        TestDatabase.insertReservation(
                client.getId(), confirmedRoom, from, to, ReservationStatus.CONFIRMED
        );
        TestDatabase.insertReservation(
                client.getId(), rejectedRoom, from, to, ReservationStatus.REJECTED
        );
        TestDatabase.insertReservation(
                client.getId(), cancelledRoom, from, to, ReservationStatus.CANCELLED
        );

        List<Room> available = service.getAvailableRooms(from, to);

        assertFalse(containsRoom(available, pendingRoom));
        assertFalse(containsRoom(available, confirmedRoom));
        assertTrue(containsRoom(available, rejectedRoom));
        assertTrue(containsRoom(available, cancelledRoom));
        assertEquals(48, available.size());
    }

    @ParameterizedTest
    @MethodSource("invalidDateRanges")
    void rejectsInvalidDatesForAvailability(LocalDate invalidFrom, LocalDate invalidTo, String message) {
        RemoteException error = assertThrows(
                RemoteException.class,
                () -> service.getAvailableRooms(invalidFrom, invalidTo)
        );

        assertTrue(error.getMessage().contains(message));
    }

    @ParameterizedTest
    @MethodSource("invalidDateRanges")
    void rejectsInvalidDatesForReservation(LocalDate invalidFrom, LocalDate invalidTo, String message) {
        RemoteException error = assertThrows(
                RemoteException.class,
                () -> service.makeReservation(client.getId(), roomId, invalidFrom, invalidTo)
        );

        assertTrue(error.getMessage().contains(message));
    }

    @Test
    void createsPendingReservation() throws Exception {
        assertTrue(service.makeReservation(client.getId(), roomId, from, to));

        List<Reservation> reservations = service.getClientsReservations(client.getId());
        assertEquals(1, reservations.size());
        int reservationId = reservations.get(0).getId();
        assertEquals(roomId, TestDatabase.reservationRoomId(reservationId));
        assertEquals(from, TestDatabase.reservationDateFrom(reservationId));
        assertEquals(to, TestDatabase.reservationDateTo(reservationId));
        assertEquals(ReservationStatus.PENDING, TestDatabase.reservationStatus(reservationId));
    }

    @Test
    void refusesOverlappingReservationButAllowsCheckoutBoundary() throws Exception {
        assertTrue(service.makeReservation(client.getId(), roomId, from, to));
        assertFalse(service.makeReservation(
                client.getId(), roomId, from.plusDays(1), to.plusDays(1)
        ));
        assertTrue(service.makeReservation(
                client.getId(), roomId, to, to.plusDays(2)
        ));

        assertEquals(2, service.getClientsReservations(client.getId()).size());
    }

    @Test
    void rejectsUnknownRoom() {
        RemoteException error = assertThrows(
                RemoteException.class,
                () -> service.makeReservation(client.getId(), Integer.MAX_VALUE, from, to)
        );

        assertTrue(error.getMessage().contains("does not exist"));
    }

    @Test
    void wrapsForeignKeyFailureForUnknownClient() {
        RemoteException error = assertThrows(
                RemoteException.class,
                () -> service.makeReservation(Integer.MAX_VALUE, roomId, from, to)
        );

        assertTrue(error.getMessage().contains("Error while creating reservation request"));
        assertNotNull(error.getCause());
    }

    @Test
    void reservationLifecycleSupportsConfirmAndCancel() throws Exception {
        service.makeReservation(client.getId(), roomId, from, to);
        int reservationId = service.getPendingReservations().get(0).getId();

        assertTrue(service.confirmReservation(reservationId));
        assertFalse(service.confirmReservation(reservationId));
        assertFalse(service.rejectReservation(reservationId));
        assertTrue(service.cancelReservation(reservationId));
        assertFalse(service.cancelReservation(reservationId));
        assertTrue(service.getPendingReservations().isEmpty());
        assertEquals(
                ReservationStatus.CANCELLED,
                TestDatabase.reservationStatus(reservationId)
        );
    }

    @Test
    void rejectedReservationCannotBeConfirmedOrCancelled() throws Exception {
        service.makeReservation(client.getId(), roomId, from, to);
        int reservationId = service.getPendingReservations().get(0).getId();

        assertTrue(service.rejectReservation(reservationId));
        assertFalse(service.rejectReservation(reservationId));
        assertFalse(service.confirmReservation(reservationId));
        assertFalse(service.cancelReservation(reservationId));
    }

    @ParameterizedTest
    @MethodSource("invalidRegistrationData")
    void validatesRegistrationData(String name, String email, String password, String message) {
        RemoteException error = assertThrows(
                RemoteException.class,
                () -> service.registerClient(name, email, password)
        );

        assertTrue(error.getMessage().contains(message));
    }

    @Test
    void registrationTrimsIdentityAndLoginUsesStoredCredentials() throws Exception {
        Client registered = service.registerClient(
                "  Alice Smith  ",
                "  alice@example.com  ",
                "secret"
        );

        assertEquals("Alice Smith", TestDatabase.clientName(registered.getId()));
        assertEquals("alice@example.com", registered.getEmail());
        assertEquals(registered.getId(), service.loginClient(
                " alice@example.com ",
                "secret"
        ).getId());
    }

    @Test
    void duplicateRegistrationIsReportedAsRemoteFailure() throws Exception {
        service.registerClient("Alice", "duplicate@example.com", "secret");

        RemoteException error = assertThrows(
                RemoteException.class,
                () -> service.registerClient("Bob", "duplicate@example.com", "other")
        );

        assertTrue(error.getMessage().contains("Error while registering client"));
        assertNotNull(error.getCause());
    }

    @ParameterizedTest
    @MethodSource("invalidLoginData")
    void validatesLoginData(String email, String password, String message) {
        RemoteException error = assertThrows(
                RemoteException.class,
                () -> service.loginClient(email, password)
        );

        assertTrue(error.getMessage().contains(message));
    }

    @Test
    void wrongLoginCredentialsAreRejected() {
        RemoteException wrongPassword = assertThrows(
                RemoteException.class,
                () -> service.loginClient("existing@example.com", "wrong")
        );
        RemoteException unknownEmail = assertThrows(
                RemoteException.class,
                () -> service.loginClient("missing@example.com", "secret")
        );

        assertTrue(wrongPassword.getMessage().contains("Invalid email or password"));
        assertTrue(unknownEmail.getMessage().contains("Invalid email or password"));
    }

    @Test
    void verifiesAdminCredentialsExactlyExceptForLoginWhitespace() throws Exception {
        assertTrue(service.verifyAdmin("admin", "admin"));
        assertTrue(service.verifyAdmin("  admin  ", "admin"));
        assertFalse(service.verifyAdmin("Admin", "admin"));
        assertFalse(service.verifyAdmin("admin", " admin "));
        assertFalse(service.verifyAdmin(null, "admin"));
        assertFalse(service.verifyAdmin("admin", null));
    }

    private boolean containsRoom(List<Room> rooms, int expectedRoomId) {
        return rooms.stream().anyMatch(room -> room.getId() == expectedRoomId);
    }
}
