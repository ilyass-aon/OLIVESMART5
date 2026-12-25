package ma.olivesmart.farmharvest.service;

import ma.olivesmart.farmharvest.domain.Role;
import ma.olivesmart.farmharvest.domain.User;
import ma.olivesmart.farmharvest.repository.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class DemoDataSeeder implements ApplicationRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedUser("farmer1", "farmer123", "farmer1@olivesmart.ma", Role.AGRICULTEUR);
        seedUser("agronomist1", "agro123", "agronomist1@olivesmart.ma", Role.AGRONOME);
        seedUser("ds1", "ds123", "ds1@olivesmart.ma", Role.DATA_SCIENTIST);
        seedUser("admin1", "admin123", "admin1@olivesmart.ma", Role.ADMIN);
    }

    private void seedUser(String username, String rawPassword, String email, Role role) {
        if (!userRepository.existsByUsername(username)) {
            userRepository.save(new User(
                    UUID.randomUUID(),
                    username,
                    passwordEncoder.encode(rawPassword),
                    email,
                    role,
                    Instant.now()
            ));
        }
    }
}
