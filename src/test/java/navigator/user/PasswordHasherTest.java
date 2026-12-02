package navigator.user;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {

    @Test
    void hashPasswordWithCorrectPrefix() {
        char[] password = "secret123".toCharArray();

        String hash = PasswordHasher.hash(password);

        assertNotNull(hash);
        // 5хеш начинается с нужного префикса (Argon2id с нашими параметрами)
        assertTrue(hash.startsWith("$argon2id$v=19$m=19456,t=2,p=1$"));
        // Общая длина хеша должна быть примерно 100 символов (префикс+ соль + хеш)
        assertTrue(hash.length() > 80);
    }

    @Test
    void matchCorrectPassword() {
        char[] password = "dummyPassword".toCharArray();
        String hash = PasswordHasher.hash(password);

        // Проверяем, что правильный пароль подходит к этому хешу
        assertTrue(PasswordHasher.matches(password, hash));
    }

    @Test
    void notMatchIncorrectPassword() {
        char[] password = "correctPassword".toCharArray();
        String hash = PasswordHasher.hash(password);


        assertFalse(PasswordHasher.matches("wrongPassword".toCharArray(), hash));
    }

    @Test
    void produceDifferentHashesForSamePasswordBecauseOfSalt() {
        char[] password = "samePassword".toCharArray();

        String hash1 = PasswordHasher.hash(password);
        String hash2 = PasswordHasher.hash(password);

        assertNotEquals(hash1, hash2);

        assertTrue(PasswordHasher.matches(password, hash1));
        assertTrue(PasswordHasher.matches(password, hash2));
    }

    @Test
    void throwExceptionForEmptyPassword() {
        assertThrows(IllegalArgumentException.class, () -> {
            PasswordHasher.hash(new char[0]);
        });
    }

    @Test
    void rhrowExceptionForNullPassword() {
        assertThrows(IllegalArgumentException.class, () -> {
            PasswordHasher.hash(null);
        });
    }

    @Test
    void notMatchIfPasswordTooLong() {
        char[] longPassword = new char[1025];
        java.util.Arrays.fill(longPassword, 'ы');

        assertThrows(IllegalArgumentException.class, () -> {
            PasswordHasher.hash(longPassword);
        });

        assertFalse(PasswordHasher.matches(longPassword, "dummy-hash"));
    }

    @Test
    void notMatchInvalidHashFormat() {
        // Если хеш плохой - matches вернет false
        assertFalse(PasswordHasher.matches("password".toCharArray(), "invalid-hash"));
        assertFalse(PasswordHasher.matches("password".toCharArray(), null));
        assertFalse(PasswordHasher.matches("password".toCharArray(), "$argon2id$v=19$m=19456,t=2,p=1$VERY-BAD-HASH"));
    }
}