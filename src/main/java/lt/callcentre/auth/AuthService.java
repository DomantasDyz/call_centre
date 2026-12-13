package lt.callcentre.auth;

import lt.callcentre.model.User;
import lt.callcentre.model.UserRole;
import lt.callcentre.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public class AuthService {
    private final UserRepository userRepository;

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User authenticate(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Basic ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Reikalingas Basic Auth prisijungimas.");
        }

        try {
            String encodedCredentials = authorizationHeader.substring(6);
            String credentials = new String(
                    Base64.getDecoder().decode(encodedCredentials),
                    StandardCharsets.UTF_8
            );

            int separator = credentials.indexOf(':');
            if (separator < 0) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Neteisingi prisijungimo duomenys.");
            }

            String username = credentials.substring(0, separator);
            String password = credentials.substring(separator + 1);
            User user = userRepository.findByUsername(username);

            if (user == null || !user.getPassword().equals(password)) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Neteisingi prisijungimo duomenys.");
            }

            return user;
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Neteisingas Basic Auth formatas.");
        }
    }

    public void requireRole(User user, UserRole requiredRole) {
        if (user.getRole() != requiredRole) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Šiam veiksmui nepakanka teisių.");
        }
    }
}
