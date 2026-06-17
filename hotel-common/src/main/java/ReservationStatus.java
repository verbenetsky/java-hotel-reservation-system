import java.io.Serializable;

public enum ReservationStatus implements Serializable {
    CONFIRMED,
    PENDING,
    REJECTED,
    CANCELLED
}
