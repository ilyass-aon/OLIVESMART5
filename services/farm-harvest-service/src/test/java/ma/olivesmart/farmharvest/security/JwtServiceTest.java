package ma.olivesmart.farmharvest.security;

import io.jsonwebtoken.JwtException;
import ma.olivesmart.farmharvest.domain.Role;
import ma.olivesmart.farmharvest.domain.User;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private KeyPair generateRsaKeyPair() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        return gen.generateKeyPair();
    }

    @Test
    void generateAndParse_rs256ClaimsPreserved() throws Exception {
        KeyPair kp = generateRsaKeyPair();
        JwtService jwtService = new JwtService(kp.getPrivate(), kp.getPublic(), 3600);

        UUID userId = UUID.randomUUID();
        String parcelId = UUID.randomUUID().toString();
        User user = new User(userId, "farmer1", "hash", "f1@olivesmart.ma", Role.AGRICULTEUR, Instant.now());

        String token = jwtService.generateToken(user, List.of(parcelId));
        AuthPrincipal principal = jwtService.parseToken(token);

        assertEquals(userId, principal.userId());
        assertEquals("farmer1", principal.username());
        assertEquals(Role.AGRICULTEUR, principal.role());
        assertEquals(List.of(parcelId), principal.parcelIds());
        assertTrue(principal.canAccessParcel(UUID.fromString(parcelId)));
        assertFalse(principal.canAccessParcel(UUID.randomUUID()));
    }

    @Test
    void parseToken_rejectsTokenSignedWithDifferentKey() throws Exception {
        KeyPair kp1 = generateRsaKeyPair();
        KeyPair kp2 = generateRsaKeyPair();
        JwtService signer = new JwtService(kp1.getPrivate(), kp1.getPublic(), 3600);
        JwtService verifier = new JwtService(kp2.getPrivate(), kp2.getPublic(), 3600);

        User user = new User(UUID.randomUUID(), "admin1", "hash", "a@olivesmart.ma", Role.ADMIN, Instant.now());
        String token = signer.generateToken(user, List.of("*"));

        assertThrows(JwtException.class, () -> verifier.parseToken(token));
    }
}
