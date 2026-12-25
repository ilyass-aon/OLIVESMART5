package ma.olivesmart.farmharvest.security;

import ma.olivesmart.farmharvest.domain.Role;
import java.util.List;
import java.util.UUID;

public record AuthPrincipal(UUID userId, String username, Role role, List<String> parcelIds) {
    public boolean canAccessAllParcels() {
        return role != Role.AGRICULTEUR || parcelIds.contains("*");
    }

    public boolean canAccessParcel(UUID parcelId) {
        if (canAccessAllParcels()) {
            return true;
        }
        return parcelIds.contains(parcelId.toString());
    }

    public List<UUID> allowedParcelUuids() {
        return parcelIds.stream()
                .filter(id -> !"*".equals(id))
                .map(UUID::fromString)
                .toList();
    }
}
