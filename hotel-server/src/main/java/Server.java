import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class Server {

    private static final int RMI_PORT = Integer.getInteger("hotel.rmi.port", 1099);

    public static void main(String[] args) {
        try {
            DatabaseManager.initDatabase();

            Registry registry = LocateRegistry.createRegistry(RMI_PORT); // tworzenie rejestru RMI
            HotelService service = new HotelServiceImpl();

            registry.rebind("HotelService", service); // dodawanie uslugi do rejestru RMI pod nazwa HotelService
            // obiekt service bedzie dostepny dla klientow pod nazwa HotelService

            System.out.println("RMI server is running on port " + RMI_PORT + ".");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
