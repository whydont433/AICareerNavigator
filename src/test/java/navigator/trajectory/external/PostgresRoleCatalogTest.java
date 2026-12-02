package navigator.trajectory.external;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

public class PostgresRoleCatalogTest {

    @Test
    void findRolesFromDatabase() {
        PostgresRoleCatalog catalog = new PostgresRoleCatalog();

        List<RoleInfo> roles = catalog.all();

        assertNotNull(roles);
        assertEquals(2, roles.size());
        assertEquals("java", roles.get(0).name());
        assertEquals("python", roles.get(1).name());
    }

    @Test
    void shouldCheckIfRoleExists() {
        PostgresRoleCatalog catalog = new PostgresRoleCatalog();
        assertTrue(catalog.exists("1"));  // в DML должна быть java
        assertFalse(catalog.exists("993")); // нет такой
    }
}

