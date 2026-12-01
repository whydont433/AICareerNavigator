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
        User user = service.register("JohnDoe");
        assertEquals("JohnDoe", user.name());
        assertTrue(service.isLoggedIn());
        assertEquals(user, service.requireUser());
    }
    @Test
    void throwExceptionWhenRegExistingUser() {
        service.register("JohnDoe");
        assertThrows(IllegalArgumentException.class, () -> {
            service.register("JohnDoe");
        });
    }
    @Test
    void throwExceptionWhenLoggingInUnknownUser() {
        assertThrows(IllegalArgumentException.class, () -> {
            service.login("JohnDoe");
        });
    }
}