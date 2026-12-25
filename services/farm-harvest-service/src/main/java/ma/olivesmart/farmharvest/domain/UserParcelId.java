package ma.olivesmart.farmharvest.domain;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class UserParcelId implements Serializable {
    private UUID userId;
    private UUID parcelId;

    public UserParcelId() {}

    public UserParcelId(UUID userId, UUID parcelId) {
        this.userId = userId;
        this.parcelId = parcelId;
    }

    public UUID getUserId() { return userId; }
    public UUID getParcelId() { return parcelId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UserParcelId that)) return false;
        return Objects.equals(userId, that.userId) && Objects.equals(parcelId, that.parcelId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, parcelId);
    }
}
