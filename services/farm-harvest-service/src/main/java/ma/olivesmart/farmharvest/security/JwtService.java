package ma.olivesmart.farmharvest.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import ma.olivesmart.farmharvest.domain.Role;
import ma.olivesmart.farmharvest.domain.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class JwtService {
    private final PrivateKey privateKey;
    private final PublicKey publicKey;
    private final long expirationSeconds;

    @Autowired
    public JwtService(
            @Value("${app.jwt.private-key-path}") String privateKeyPath,
            @Value("${app.jwt.public-key-path}") String publicKeyPath,
            @Value("${app.jwt.expiration-seconds:86400}") long expirationSeconds) {
        this.privateKey = loadPrivateKey(Path.of(privateKeyPath));
        this.publicKey = loadPublicKey(Path.of(publicKeyPath));
        this.expirationSeconds = expirationSeconds;
    }

    public JwtService(PrivateKey privateKey, PublicKey publicKey, long expirationSeconds) {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.expirationSeconds = expirationSeconds;
    }

    public String generateToken(User user, List<String> parcelIds) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim("username", user.getUsername())
                .claim("role", user.getRole().name())
                .claim("parcel_ids", parcelIds)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationSeconds)))
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
    }

    @SuppressWarnings("unchecked")
    public AuthPrincipal parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(publicKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        UUID userId = UUID.fromString(claims.getSubject());
        String username = claims.get("username", String.class);
        Role role = Role.valueOf(claims.get("role", String.class));
        List<String> parcelIds = claims.get("parcel_ids", List.class);
        return new AuthPrincipal(userId, username, role, parcelIds == null ? List.of() : parcelIds);
    }

    private static PrivateKey loadPrivateKey(Path path) {
        try {
            String pem = Files.readString(path)
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s+", "");
            byte[] decoded = Base64.getDecoder().decode(pem);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (IOException | java.security.GeneralSecurityException e) {
            throw new IllegalStateException("Impossible de charger la cle privee RSA: " + path, e);
        }
    }

    private static PublicKey loadPublicKey(Path path) {
        try {
            String pem = Files.readString(path)
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s+", "");
            byte[] decoded = Base64.getDecoder().decode(pem);
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decoded));
        } catch (IOException | java.security.GeneralSecurityException e) {
            throw new IllegalStateException("Impossible de charger la cle publique RSA: " + path, e);
        }
    }
}
