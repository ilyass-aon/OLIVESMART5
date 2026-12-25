package ma.olivesmart.farmharvest.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ma.olivesmart.farmharvest.domain.Role;
import ma.olivesmart.farmharvest.domain.User;
import ma.olivesmart.farmharvest.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthService.LoginResult login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.username(), request.password());
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = authService.register(
                request.username(), request.password(), request.email(), request.role(), request.parcelIds()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getRole()));
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}
    public record RegisterRequest(
            @NotBlank String username,
            @NotBlank String password,
            @NotBlank @Email String email,
            @NotNull Role role,
            List<UUID> parcelIds
    ) {}
    public record UserResponse(UUID id, String username, String email, Role role) {}
}
