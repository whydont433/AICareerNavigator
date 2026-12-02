package navigator.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class UserServiceTest {

    private UserService service;
    private MemoryUserRepository repository;

    @BeforeEach
    void setUp() {
        repository = new MemoryUserRepository();
        service = new UserService(repository);
    }

    @Test
    void newUserRegistration() {
        User user = service.register("JohnDoe","password".toCharArray());
        assertEquals("JohnDoe", user.name());
        assertTrue(service.isLoggedIn());
        assertEquals(user, service.requireUser());
    }
    @Test
    void throwExceptionWhenRegExistingUser() {
        service.register("JohnDoe","password".toCharArray());
        assertThrows(IllegalArgumentException.class, () -> {
            service.register("JohnDoe","password".toCharArray());
        });
    }
    @Test
    void throwExceptionWhenLoggingInUnknownUser() {
        assertThrows(IllegalArgumentException.class, () -> {
            service.login("JohnDoe","password".toCharArray());
        });
    }
}