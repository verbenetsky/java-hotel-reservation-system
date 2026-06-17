import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotelServiceConcurrencyTest {

    private final List<HotelServiceImpl> exportedServices = new ArrayList<>();
    private Client client;
    private int roomId;
    private LocalDate from;
    private LocalDate to;

    @BeforeEach
    void setUp() throws Exception {
        TestDatabase.reset();
        client = TestDatabase.createClient("race@example.com");
        roomId = TestDatabase.roomId("101");
        from = LocalDate.now().plusDays(60);
        to = from.plusDays(5);
    }

    @AfterEach
    void tearDown() throws Exception {
        for (HotelServiceImpl service : exportedServices) {
            UnicastRemoteObject.unexportObject(service, true);
        }
    }

    @Test
    @Timeout(15)
    void oneServiceAllowsExactlyOneWinnerForSameRoomAndDates() throws Exception {
        HotelServiceImpl service = newService();
        List<Callable<Boolean>> attempts = new ArrayList<>();

        for (int i = 0; i < 32; i++) {
            attempts.add(() -> service.makeReservation(client.getId(), roomId, from, to));
        }

        List<Boolean> results = runTogether(attempts);

        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, countReservationsForRoom(roomId));
    }

    @RepeatedTest(10)
    @Timeout(20)
    // robi to samo co wyzej ale 10 razy
    void reservationSemaphorePreventsDoubleBookingUnderRepeatedContention() throws Exception {
        HotelServiceImpl service = newService();
        List<Callable<Boolean>> attempts = new ArrayList<>();

        for (int i = 0; i < 40; i++) {
            attempts.add(() -> service.makeReservation(client.getId(), roomId, from, to));
        }

        List<Boolean> results = runTogether(attempts);

        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, countReservationsForRoom(roomId));
    }

    @Test
    @Timeout(20)
    // ten sam pokoj ale rozne daty -> wszystko powinno sie udac
    void nonOverlappingRequestsForSameRoomAllSucceedUnderContention() throws Exception {
        HotelServiceImpl service = newService();
        List<Callable<Boolean>> attempts = new ArrayList<>();

        for (int i = 0; i < 24; i++) {
            LocalDate requestFrom = from.plusDays(i);
            LocalDate requestTo = requestFrom.plusDays(1);
            attempts.add(() -> service.makeReservation(
                    client.getId(), roomId, requestFrom, requestTo
            ));
        }

        List<Boolean> results = runTogether(attempts);

        assertTrue(results.stream().allMatch(Boolean::booleanValue));
        assertEquals(24, countReservationsForRoom(roomId));
    }

    @Test
    @Timeout(20)
    // te same date ale rozne pokoje
    void sameDatesForDifferentRoomsDoNotBlockEachOtherLogically() throws Exception {
        HotelServiceImpl service = newService();
        List<Room> rooms = service.getAllRooms().subList(0, 30);
        List<Callable<Boolean>> attempts = new ArrayList<>();

        for (Room room : rooms) {
            attempts.add(() -> service.makeReservation(
                    client.getId(), room.getId(), from, to
            ));
        }

        List<Boolean> results = runTogether(attempts);

        assertTrue(results.stream().allMatch(Boolean::booleanValue));
        assertEquals(30, TestDatabase.count("SELECT COUNT(*) FROM reservations"));
    }

    @Test
    @Timeout(15)
    // race condition przy rejestracji
    void concurrentDuplicateRegistrationCreatesOneAccount() throws Exception {
        HotelServiceImpl service = newService();
        List<Callable<Boolean>> attempts = new ArrayList<>();

        for (int i = 0; i < 30; i++) {
            int attempt = i;
            attempts.add(() -> {
                try {
                    service.registerClient(
                            "Concurrent Client " + attempt,
                            "same@example.com",
                            "secret"
                    );
                    return true;
                } catch (RemoteException expectedDuplicate) {
                    return false;
                }
            });
        }

        List<Boolean> results = runTogether(attempts);

        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, TestDatabase.count(
                "SELECT COUNT(*) FROM clients WHERE email = 'same@example.com'"
        ));
    }

    @RepeatedTest(10)
    @Timeout(15)
    // Ten test sprawdza, czy przy wielu jednoczesnych próbach potwierdzenia i odrzucenia tej
        // samej rezerwacji tylko jedna operacja zmiany statusu zakończy się sukcesem
    // CONFIRM vs REJECT
    void competingConfirmAndRejectOperationsHaveExactlyOneWinner() throws Exception {
        HotelServiceImpl service = newService();
        assertTrue(service.makeReservation(client.getId(), roomId, from, to));
        int reservationId = service.getPendingReservations().get(0).getId();
        List<Callable<Boolean>> transitions = new ArrayList<>();

        for (int i = 0; i < 15; i++) {
            transitions.add(() -> service.confirmReservation(reservationId));
            transitions.add(() -> service.rejectReservation(reservationId));
        }

        List<Boolean> results = runTogether(transitions);
        ReservationStatus finalStatus = TestDatabase.reservationStatus(reservationId);

        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        assertTrue(
                finalStatus == ReservationStatus.CONFIRMED
                        || finalStatus == ReservationStatus.REJECTED
        );
    }

    @RepeatedTest(10)
    @Timeout(15)
    // CONFIRM vs REJECT vs CANCEL
    void mixedTransitionsFollowOnlyValidStatePaths() throws Exception {
        HotelServiceImpl service = newService();
        assertTrue(service.makeReservation(client.getId(), roomId, from, to));
        int reservationId = service.getPendingReservations().get(0).getId();
        List<Callable<Boolean>> transitions = new ArrayList<>();

        for (int i = 0; i < 10; i++) {
            transitions.add(() -> service.confirmReservation(reservationId));
            transitions.add(() -> service.rejectReservation(reservationId));
            transitions.add(() -> service.cancelReservation(reservationId));
        }

        List<Boolean> results = runTogether(transitions);
        long successfulTransitions = results.stream().filter(Boolean::booleanValue).count();
        ReservationStatus finalStatus = TestDatabase.reservationStatus(reservationId);

        assertTrue(successfulTransitions == 1 || successfulTransitions == 2);
        if (successfulTransitions == 2) {
            assertEquals(ReservationStatus.CANCELLED, finalStatus);
        }
    }

    @Test
    @Timeout(20)
    // jedna rezerwacja jest anulowana
    void cancellationRacingWithNewBookingsNeverLeavesDoubleBooking() throws Exception {
        HotelServiceImpl service = newService();
        assertTrue(service.makeReservation(client.getId(), roomId, from, to));
        int existingReservationId = service.getPendingReservations().get(0).getId();
        List<Callable<Boolean>> operations = new ArrayList<>();

        operations.add(() -> service.cancelReservation(existingReservationId));
        for (int i = 0; i < 30; i++) {
            operations.add(() -> service.makeReservation(
                    client.getId(), roomId, from, to
            ));
        }

        runTogether(operations);

        assertTrue(activeReservationsForRoom(roomId) <= 1);
    }

    @Test
    void serviceUsesFairSinglePermitSemaphoresForSharedWrites() throws Exception {
        HotelServiceImpl service = newService();

        assertFairSinglePermitSemaphore(service, "reservationSemaphore");
        assertFairSinglePermitSemaphore(service, "reservationStatusSemaphore");
        assertFairSinglePermitSemaphore(service, "clientRegisterSemaphore");
    }

    private HotelServiceImpl newService() throws RemoteException {
        HotelServiceImpl service = new HotelServiceImpl();
        exportedServices.add(service);
        return service;
    }

    private int countReservationsForRoom(int expectedRoomId) throws Exception {
        return TestDatabase.count(
                "SELECT COUNT(*) FROM reservations WHERE room_id = ?",
                expectedRoomId
        );
    }

    private int activeReservationsForRoom(int expectedRoomId) throws Exception {
        return TestDatabase.count(
                "SELECT COUNT(*) FROM reservations " +
                        "WHERE room_id = ? AND status IN ('PENDING', 'CONFIRMED')",
                expectedRoomId
        );
    }

    private void assertFairSinglePermitSemaphore(HotelServiceImpl service, String fieldName)
            throws Exception {
        Field field = HotelServiceImpl.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        Semaphore semaphore = (Semaphore) field.get(service);

        assertTrue(semaphore.isFair());
        assertEquals(1, semaphore.availablePermits());
        assertFalse(semaphore.hasQueuedThreads());
    }

    private static <T> List<T> runTogether(List<Callable<T>> tasks) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(tasks.size()); // tworzy pule watkow
        CountDownLatch ready = new CountDownLatch(tasks.size()); // sluzy do sprawdzenia czy wszystkie watki sa gotowe
        CountDownLatch start = new CountDownLatch(1); // wspolny start wszytkich watkow
        List<Future<T>> futures = new ArrayList<>();

        try {
            for (Callable<T> task : tasks) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return task.call();
                }));
            }

            assertTrue(ready.await(5, TimeUnit.SECONDS), "Workers did not become ready");
            start.countDown(); // puszczanie wsyztkich watkow na raz

            // zbieranie wynikow
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(10, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }
}
