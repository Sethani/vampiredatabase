package nl.sol.vampiredatabase.auth.service;

import at.favre.lib.crypto.bcrypt.BCrypt;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class PasswordService {

    public boolean matches(String rawPassword, String storedHash) {
        return BCrypt.verifyer().verify(rawPassword.toCharArray(), storedHash).verified;
    }

    public String hash(String rawPassword) {
        return BCrypt.withDefaults().hashToString(12, rawPassword.toCharArray());
    }
}
