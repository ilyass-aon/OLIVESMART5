package ma.olivesmart.datafeature.security;

import java.util.List;
import java.util.UUID;

public record AuthPrincipal(UUID userId, String username, String role, List<String> parcelIds, String rawToken) {
    public boolean canAccessAllParcels() {
        return !"AGRICULTEUR".equals(role) || parcelIds.contains("*");
    }

    public boolean canAccessParcel(UUID parcelId) {
        return canAccessAllParcels() || parcelIds.contains(parcelId.toString());
    }
}
