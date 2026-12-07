package org.example.coursemanagement;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Fixed format version 2: PBKDF2-HMAC-SHA256, 210000 rounds, 16-byte salt, 256-bit hash. */
final class PasswordHashes {
    private PasswordHashes() { }
    static BusinessRepository.User user(String role, String id, String name, String password) {
        if (password == null || password.isBlank()) { throw new IllegalArgumentException("密码不能为空或仅含空白"); }
        var salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        var chars = password.toCharArray();
        var spec = new PBEKeySpec(chars, salt, 210000, 256);
        try {
            var hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return new BusinessRepository.User(role, id, name, Base64.getEncoder().encodeToString(salt),
                    Base64.getEncoder().encodeToString(hash));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("密码派生算法不可用", exception);
        } finally {
            spec.clearPassword();
            Arrays.fill(chars, '\0');
        }
    }
    static void validate(String salt, String hash) {
        if (salt == null || hash == null || Base64.getDecoder().decode(salt).length != 16
                || Base64.getDecoder().decode(hash).length != 32) {
            throw new IllegalArgumentException("密码派生字段无效");
        }
    }

    static boolean matches(String password, String encodedSalt, String encodedHash) {
        try {
            validate(encodedSalt, encodedHash);
            var salt = Base64.getDecoder().decode(encodedSalt);
            var expected = Base64.getDecoder().decode(encodedHash);
            var chars = password.toCharArray();
            var spec = new PBEKeySpec(chars, salt, 210000, 256);
            try {
                var actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                        .generateSecret(spec).getEncoded();
                return MessageDigest.isEqual(expected, actual);
            } finally {
                spec.clearPassword();
                Arrays.fill(chars, '\0');
            }
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            return false;
        }
    }
}
