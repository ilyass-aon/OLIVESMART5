package ma.olivesmart.forecastplanning.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class JwtVerifierService {
    private final PublicKey publicKey;

    @Autowired
    public JwtVerifierService(@Value("${app.jwt.public-key-path}") String publicKeyPath) {
        this.publicKey = loadPublicKey(Path.of(publicKeyPath));
    }

    public JwtVerifierService(PublicKey publicKey) {
        this.publicKey = publicKey;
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
        String role = claims.get("role", String.class);
        List<String> parcelIds = claims.get("parcel_ids", List.class);
        return new AuthPrincipal(userId, username, role, parcelIds == null ? List.of() : parcelIds, token);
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
