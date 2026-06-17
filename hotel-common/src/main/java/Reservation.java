import java.io.Serializable;
import java.time.LocalDate;

public class Reservation implements Serializable {

    private final int id;
    private final LocalDate dateFrom;
    private final LocalDate dateTo;
    private final ReservationStatus reservationStatus;
    private final int clientId;
    private final int roomId;

    public Reservation(int id, LocalDate dateFrom, LocalDate dateTo, ReservationStatus reservationStatus, int clientId, int roomId) {
        this.id = id;
        this.dateFrom = dateFrom;
        this.dateTo = dateTo;
        this.reservationStatus = reservationStatus;
        this.clientId = clientId;
        this.roomId = roomId;
    }

    public int getId() {
        return id;
    }

    @Override
    public String toString() {
        return "Reservation{" +
                "id=" + id +
                ", clientId=" + clientId +
                ", roomId=" + roomId +
                ", dateFrom=" + dateFrom +
                ", dateTo=" + dateTo +
                ", status=" + reservationStatus +
                '}';
    }
}
