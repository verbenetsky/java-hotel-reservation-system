import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationDaoTest {

    private static final LocalDate BASE = LocalDate.of(2035, 1, 10);

    private ReservationDao reservationDao;
    private int clientId;
    private int roomId;

    @BeforeEach
    void setUp() throws Exception {
        TestDatabase.reset();
        reservationDao = new ReservationDao();
        clientId = TestDatabase.createClient("client@example.com").getId();
        roomId = TestDatabase.roomId("101");
    }

    static Stream<Arguments> overlappingRanges() {
        return Stream.of(
                Arguments.of(BASE.minusDays(1), BASE.plusDays(1)),
                Arguments.of(BASE.plusDays(4), BASE.plusDays(6)),
                Arguments.of(BASE.plusDays(1), BASE.plusDays(4)),
                Arguments.of(BASE.minusDays(1), BASE.plusDays(6)),
                Arguments.of(BASE, BASE.plusDays(5))
        );
    }

    static Stream<Arguments> touchingRanges() {
        return Stream.of(
                Arguments.of(BASE.minusDays(2), BASE),
                Arguments.of(BASE.plusDays(5), BASE.plusDays(8))
        );
    }

    @ParameterizedTest
    @MethodSource("overlappingRanges")
    void pendingReservationBlocksEveryKindOfOverlap(LocalDate from, LocalDate to) throws Exception {
        TestDatabase.insertReservation(
                clientId, roomId, BASE, BASE.plusDays(5), ReservationStatus.PENDING
        );

        assertFalse(reservationDao.isRoomAvailable(roomId, from, to));
    }

    @ParameterizedTest
    @MethodSource("touchingRanges")
    void adjacentReservationsDoNotOverlap(LocalDate from, LocalDate to) throws Exception {
        TestDatabase.insertReservation(
                clientId, roomId, BASE, BASE.plusDays(5), ReservationStatus.CONFIRMED
        );

        assertTrue(reservationDao.isRoomAvailable(roomId, from, to));
    }

    @Test
    void rejectedAndCancelledReservationsReleaseRoom() throws Exception {
        TestDatabase.insertReservation(
                clientId, roomId, BASE, BASE.plusDays(2), ReservationStatus.REJECTED
        );
        TestDatabase.insertReservation(
                clientId, roomId, BASE.plusDays(2), BASE.plusDays(4), ReservationStatus.CANCELLED
        );

        assertTrue(reservationDao.isRoomAvailable(roomId, BASE, BASE.plusDays(4)));
    }

    @Test
    void createReservationUsesPendingStatus() throws Exception {
        reservationDao.createReservation(clientId, roomId, BASE, BASE.plusDays(3));

        List<Reservation> reservations = reservationDao.getClientsReservations(clientId);
        assertEquals(1, reservations.size());
        assertEquals(
                ReservationStatus.PENDING,
                TestDatabase.reservationStatus(reservations.get(0).getId())
        );
    }

    @Test
    void clientReservationsAreFilteredAndOrderedByStartDate() throws Exception {
        int otherClient = TestDatabase.createClient("other@example.com").getId();
        int otherRoom = TestDatabase.roomId("102");
        TestDatabase.insertReservation(
                clientId, roomId, BASE.plusDays(5), BASE.plusDays(6), ReservationStatus.PENDING
        );
        TestDatabase.insertReservation(
                clientId, otherRoom, BASE, BASE.plusDays(1), ReservationStatus.CONFIRMED
        );
        TestDatabase.insertReservation(
                otherClient, roomId, BASE.plusDays(2), BASE.plusDays(3), ReservationStatus.PENDING
        );

        List<Reservation> reservations = reservationDao.getClientsReservations(clientId);

        assertEquals(2, reservations.size());
        assertEquals(BASE, TestDatabase.reservationDateFrom(reservations.get(0).getId()));
        assertEquals(
                BASE.plusDays(5),
                TestDatabase.reservationDateFrom(reservations.get(1).getId())
        );
        assertTrue(reservations.stream().allMatch(reservation -> {
            try {
                return TestDatabase.reservationClientId(reservation.getId()) == clientId;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }));
    }

    @Test
    void pendingListExcludesEveryTerminalStatus() throws Exception {
        for (ReservationStatus status : ReservationStatus.values()) {
            TestDatabase.insertReservation(
                    clientId,
                    roomId,
                    BASE.plusDays(status.ordinal() * 2L),
                    BASE.plusDays(status.ordinal() * 2L + 1),
                    status
            );
        }

        List<Reservation> pending = reservationDao.getPendingReservations();

        assertEquals(1, pending.size());
        assertEquals(
                ReservationStatus.PENDING,
                TestDatabase.reservationStatus(pending.get(0).getId())
        );
    }

    @Test
    void confirmOnlyChangesPendingReservation() throws Exception {
        int id = TestDatabase.insertReservation(
                clientId, roomId, BASE, BASE.plusDays(1), ReservationStatus.PENDING
        );

        assertTrue(reservationDao.confirmReservation(id));
        assertFalse(reservationDao.confirmReservation(id));
        assertFalse(reservationDao.rejectReservation(id));
        assertEquals(ReservationStatus.CONFIRMED, TestDatabase.reservationStatus(id));
    }

    @Test
    void rejectOnlyChangesPendingReservation() throws Exception {
        int id = TestDatabase.insertReservation(
                clientId, roomId, BASE, BASE.plusDays(1), ReservationStatus.PENDING
        );

        assertTrue(reservationDao.rejectReservation(id));
        assertFalse(reservationDao.rejectReservation(id));
        assertFalse(reservationDao.confirmReservation(id));
        assertFalse(reservationDao.cancelReservation(id));
        assertEquals(ReservationStatus.REJECTED, TestDatabase.reservationStatus(id));
    }

    @Test
    void cancelChangesPendingOrConfirmedButNotTerminalReservation() throws Exception {
        int pendingId = TestDatabase.insertReservation(
                clientId, roomId, BASE, BASE.plusDays(1), ReservationStatus.PENDING
        );
        int confirmedId = TestDatabase.insertReservation(
                clientId, roomId, BASE.plusDays(2), BASE.plusDays(3), ReservationStatus.CONFIRMED
        );

        assertTrue(reservationDao.cancelReservation(pendingId));
        assertTrue(reservationDao.cancelReservation(confirmedId));
        assertFalse(reservationDao.cancelReservation(pendingId));
        assertEquals(ReservationStatus.CANCELLED, TestDatabase.reservationStatus(pendingId));
        assertEquals(ReservationStatus.CANCELLED, TestDatabase.reservationStatus(confirmedId));
    }

    @Test
    void statusChangesReturnFalseForUnknownReservation() throws Exception {
        assertFalse(reservationDao.confirmReservation(Integer.MAX_VALUE));
        assertFalse(reservationDao.rejectReservation(Integer.MAX_VALUE));
        assertFalse(reservationDao.cancelReservation(Integer.MAX_VALUE));
    }
}
