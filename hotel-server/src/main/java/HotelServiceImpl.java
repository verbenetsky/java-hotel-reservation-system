import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Semaphore;

public class HotelServiceImpl extends UnicastRemoteObject implements HotelService {

    private static final String ADMIN_LOGIN = "admin";
    private static final String ADMIN_PASSWORD = "admin";

    private final RoomDao roomDao;
    private final ClientDao clientDao;
    private final ReservationDao reservationDao;

    private final Semaphore reservationSemaphore = new Semaphore(1, true);
    private final Semaphore clientRegisterSemaphore = new Semaphore(1, true);
    private final Semaphore reservationStatusSemaphore = new Semaphore(1, true);

    public HotelServiceImpl() throws RemoteException {
        super(); // uruchamia konstruktor UnicastRemoteObject
        this.roomDao = new RoomDao();
        this.clientDao = new ClientDao();
        this.reservationDao = new ReservationDao();
    }

    @Override
    public List<Room> getAllRooms() throws RemoteException {
        try {
            return roomDao.getAllRooms();
        } catch (Exception e) {
            throw new RemoteException("Error while loading rooms.", e);
        }
    }

    @Override
    public List<Room> getAvailableRooms(LocalDate from, LocalDate to) throws RemoteException {
        validateDates(from, to);

        try {
            return roomDao.getAvailableRooms(from, to);
        } catch (Exception e) {
            throw new RemoteException("Error while loading available rooms.", e);
        }
    }

    @Override
    public boolean makeReservation(int clientId, int roomId, LocalDate from, LocalDate to) throws RemoteException {
        validateDates(from, to);

        try {
            reservationSemaphore.acquire();

            try {
                Room room = roomDao.getRoomById(roomId);
                if (room == null) {
                    throw new RemoteException("Room with ID " + roomId + " does not exist.");
                }

                if (!reservationDao.isRoomAvailable(roomId, from, to)) {
                    return false;
                }

                reservationDao.createReservation(clientId, roomId, from, to);
                return true;

            } finally {
                reservationSemaphore.release();
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RemoteException("Reservation was interrupted.", e);

        } catch (RemoteException e) {
            throw e;

        } catch (Exception e) {
            throw new RemoteException("Error while creating reservation request.", e);
        }
    }

    @Override
    public boolean cancelReservation(int reservationId) throws RemoteException {
        try {
            reservationStatusSemaphore.acquire();

            try {
                return reservationDao.cancelReservation(reservationId);
            } finally {
                reservationStatusSemaphore.release();
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RemoteException("Cancelling reservation was interrupted.", e);
        } catch (Exception e) {
            throw new RemoteException("Error while cancelling reservation.", e);
        }
    }

    @Override
    public List<Reservation> getClientsReservations(int clientId) throws RemoteException {
        try {
            return reservationDao.getClientsReservations(clientId);
        } catch (Exception e) {
            throw new RemoteException("Error while loading client reservations.", e);
        }
    }

    @Override
    public Client registerClient(String name, String email, String password) throws RemoteException {
        validateClientData(name, email, password);

        try {
            clientRegisterSemaphore.acquire();

            try {
                return clientDao.registerClient(name.trim(), email.trim(), password);
            } finally {
                clientRegisterSemaphore.release();
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RemoteException("Registration was interrupted.", e);
        } catch (Exception e) {
            throw new RemoteException("Error while registering client.", e);
        }
    }

    @Override
    public Client loginClient(String email, String password) throws RemoteException {
        validateLoginData(email, password);

        try {
            Client client = clientDao.loginClient(email.trim(), password);
            if (client == null) {
                throw new RemoteException("Invalid email or password.");
            }

            return client;
        } catch (RemoteException e) {
            throw e;
        } catch (Exception e) {
            throw new RemoteException("Error while logging in client.", e);
        }
    }

    @Override
    public boolean verifyAdmin(String login, String password) throws RemoteException {
        if (login == null || password == null) {
            return false;
        }

        return ADMIN_LOGIN.equals(login.trim()) && ADMIN_PASSWORD.equals(password);
    }

    @Override
    public List<Reservation> getPendingReservations() throws RemoteException {
        try {
            return reservationDao.getPendingReservations();
        } catch (Exception e) {
            throw new RemoteException("Error while loading pending reservations.", e);
        }
    }

    @Override
    public boolean confirmReservation(int reservationId) throws RemoteException {
        try {
            reservationStatusSemaphore.acquire();

            try {
                return reservationDao.confirmReservation(reservationId);
            } finally {
                reservationStatusSemaphore.release();
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RemoteException("Confirming reservation was interrupted.", e);
        } catch (Exception e) {
            throw new RemoteException("Error while confirming reservation.", e);
        }
    }

    @Override
    public boolean rejectReservation(int reservationId) throws RemoteException {
        try {
            reservationStatusSemaphore.acquire();

            try {
                return reservationDao.rejectReservation(reservationId);
            } finally {
                reservationStatusSemaphore.release();
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RemoteException("Rejecting reservation was interrupted.", e);
        } catch (Exception e) {
            throw new RemoteException("Error while rejecting reservation.", e);
        }
    }

    private void validateDates(LocalDate from, LocalDate to) throws RemoteException {
        if (from == null || to == null) {
            throw new RemoteException("Reservation dates cannot be empty.");
        }

        if (from.isBefore(LocalDate.now())) {
            throw new RemoteException("Reservation start date cannot be in the past.");
        }

        if (!from.isBefore(to)) {
            throw new RemoteException("Start date must be earlier than end date.");
        }
    }

    private void validateClientData(String name, String email, String password) throws RemoteException {
        if (name == null || name.trim().isEmpty()) {
            throw new RemoteException("Client name cannot be empty.");
        }

        validateLoginData(email, password);
    }

    private void validateLoginData(String email, String password) throws RemoteException {
        if (email == null || email.trim().isEmpty()) {
            throw new RemoteException("Client email cannot be empty.");
        }

        if (!email.contains("@")) {
            throw new RemoteException("Invalid email address.");
        }

        if (password == null || password.trim().isEmpty()) {
            throw new RemoteException("Password cannot be empty.");
        }
    }
}
