import java.io.Serializable;

public class Room implements Serializable {

    private final int id;
    private final String roomNumber;
    private final RoomType type;
    private final int capacity;
    private final double price;

    public Room(int id, String roomNumber, RoomType type, int capacity, double price) {
        this.id = id;
        this.roomNumber = roomNumber;
        this.type = type;
        this.capacity = capacity;
        this.price = price;
    }

    public int getId() {
        return id;
    }

    @Override
    public String toString() {
        return "Pokój nr " + roomNumber +
                " | typ: " + formatRoomType(type) +
                " | liczba osób: " + capacity +
                " | cena za noc: " + price + " zł" +
                " | ID: " + id;
    }

    private String formatRoomType(RoomType type) {
        switch (type) {
            case SINGLE:
                return "jednoosobowy";
            case DOUBLE:
                return "dwuosobowy";
            case TWIN:
                return "dwuosobowy z osobnymi łóżkami";
            case TRIPLE:
                return "trzyosobowy";
            case FAMILY:
                return "rodzinny";
            case STUDIO:
                return "studio";
            case APARTMENT:
                return "apartament";
            case DELUXE:
                return "deluxe";
            case SUITE:
                return "suite";
            case PRESIDENTIAL_SUITE:
                return "apartament prezydencki";
            case BUSINESS:
                return "biznesowy";
            default:
                return type.name();
        }
    }
}
