import java.rmi.Remote;
import java.rmi.RemoteException;
import java.time.LocalDate;
import java.util.List;

public interface HotelService extends Remote { // interfejs zdalny RMI, metody z tego interfejsu moga byc wywolywane z innego programu (np klient)
    List<Room> getAllRooms() throws RemoteException;
    List<Room> getAvailableRooms(LocalDate from, LocalDate to) throws RemoteException;

    boolean makeReservation(int clientId, int roomId, LocalDate from, LocalDate to) throws RemoteException;

    boolean cancelReservation(int reservationId) throws RemoteException;
    List<Reservation> getClientsReservations(int clientId) throws RemoteException;

    Client registerClient(String name, String email, String password) throws RemoteException;

    Client loginClient(String email, String password) throws RemoteException;

    boolean verifyAdmin(String login, String password) throws RemoteException;

    List<Reservation> getPendingReservations() throws RemoteException;

    boolean confirmReservation(int reservationId) throws RemoteException;

    boolean rejectReservation(int reservationId) throws RemoteException;
}
