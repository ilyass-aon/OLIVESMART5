package ma.olivesmart.farmharvest.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "user_parcels")
@IdClass(UserParcelId.class)
public class UserParcel {
    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Id
    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;

    public UserParcel() {}

    public UserParcel(UUID userId, UUID parcelId) {
        this.userId = userId;
        this.parcelId = parcelId;
    }

    public UUID getUserId() { return userId; }
    public UUID getParcelId() { return parcelId; }
}
