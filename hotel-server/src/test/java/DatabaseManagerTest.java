import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DatabaseManagerTest {

    @BeforeAll
    static void setUpDatabase() throws Exception {
        TestDatabase.reset();
    }

    @Test
    void initializesAllExampleRoomsExactlyOnce() throws Exception {
        DatabaseManager.initDatabase();
        DatabaseManager.initDatabase();

        assertEquals(50, TestDatabase.count("SELECT COUNT(*) FROM rooms"));
        assertEquals(
                50,
                TestDatabase.count("SELECT COUNT(DISTINCT room_number) FROM rooms")
        );
    }
}
