package ma.olivesmart.farmharvest.service;

import ma.olivesmart.farmharvest.domain.Role;
import ma.olivesmart.farmharvest.domain.User;
import ma.olivesmart.farmharvest.domain.UserParcel;
import ma.olivesmart.farmharvest.repository.UserParcelRepository;
import ma.olivesmart.farmharvest.repository.UserRepository;
import ma.olivesmart.farmharvest.security.JwtService;
import ma.olivesmart.farmharvest.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final UserParcelRepository userParcelRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       UserParcelRepository userParcelRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.userParcelRepository = userParcelRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public LoginResult login(String username, String password) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "IDENTIFIANTS_INVALIDES",
                        "Nom d'utilisateur ou mot de passe invalide"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "IDENTIFIANTS_INVALIDES",
                    "Nom d'utilisateur ou mot de passe invalide");
        }
        List<String> parcelIds = resolveParcelIds(user);
        String token = jwtService.generateToken(user, parcelIds);
        return new LoginResult(token, user.getRole().name(), parcelIds);
    }

    @Transactional
    public User register(String username, String password, String email, Role role, List<UUID> parcelIds) {
        if (userRepository.existsByUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "UTILISATEUR_EXISTANT", "Nom d'utilisateur deja utilise");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTANT", "Adresse email deja utilisee");
        }
        User user = userRepository.save(new User(
                UUID.randomUUID(),
                username,
                passwordEncoder.encode(password),
                email,
                role,
                Instant.now()
        ));
        if (parcelIds != null && !parcelIds.isEmpty()) {
            for (UUID parcelId : parcelIds) {
                userParcelRepository.save(new UserParcel(user.getId(), parcelId));
            }
        }
        return user;
    }

    private List<String> resolveParcelIds(User user) {
        if (user.getRole() != Role.AGRICULTEUR) {
            return List.of("*");
        }
        return userParcelRepository.findByUserId(user.getId()).stream()
                .map(up -> up.getParcelId().toString())
                .toList();
    }

    public record LoginResult(String token, String role, List<String> parcelIds) {}
}
