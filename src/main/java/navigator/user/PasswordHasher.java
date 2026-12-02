package navigator.user;

import com.password4j.Argon2Function;
import com.password4j.Password;
import com.password4j.types.Argon2;

import java.io.Console;
import java.nio.CharBuffer;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PasswordHasher {
    private static final int MAX_PASSWORD_LENGTH = 1024;
    private static final int MEMORY_KIB = 19 * 1024;
    private static final int ITERATIONS = 2;
    private static final int PARALLELISM = 1;
    private static final int SALT_LENGTH = 16;
    private static final Argon2Function ARGON2 =
            Argon2Function.getInstance(MEMORY_KIB, ITERATIONS, PARALLELISM, 32, Argon2.ID);
    private static final String HASH_PREFIX =
            "$argon2id$v=19$m=" + MEMORY_KIB + ",t=" + ITERATIONS + ",p=" + PARALLELISM + "$";
    private static final Pattern ENCODED_HASH =
            Pattern.compile(Pattern.quote(HASH_PREFIX) + "([A-Za-z0-9+/]{22})\\$([A-Za-z0-9+/]{43})");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder ENCODER = Base64.getEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getDecoder();

    private PasswordHasher() {}

    static String hash(char[] password) {
        if (!validLength(password)) {
            throw new IllegalArgumentException("Пароль должен содержать от 1 до 1024 символов");
        }
        byte[] salt = new byte[SALT_LENGTH];
        RANDOM.nextBytes(salt);
        return HASH_PREFIX + ENCODER.encodeToString(salt) + "$"
                + ENCODER.encodeToString(derive(password, salt));
    }

    static boolean matches(char[] password, String encoded) {
        if (!validLength(password) || encoded == null) {
            return false;
        }
        Matcher matcher = ENCODED_HASH.matcher(encoded);
        if (!matcher.matches()) {
            return false;
        }
        byte[] salt = DECODER.decode(matcher.group(1));
        byte[] expected = DECODER.decode(matcher.group(2));
        return MessageDigest.isEqual(expected, derive(password, salt));
    }

    private static byte[] derive(char[] password, byte[] salt) {
        return Password.hash(CharBuffer.wrap(password)).addSalt(salt).with(ARGON2).getBytes();
    }

    private static boolean validLength(char[] password) {
        return password != null && password.length > 0 && password.length <= MAX_PASSWORD_LENGTH;
    }

    public static void main(String[] args) {
        Console console = System.console();
        if (console == null) {
            System.err.println("Запустите генератор хеша в терминале");
            return;
        }
        char[] password = console.readPassword("Новый пароль: ");
        if (password == null) {
            return;
        }
        try {
            System.out.println(hash(password));
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}
