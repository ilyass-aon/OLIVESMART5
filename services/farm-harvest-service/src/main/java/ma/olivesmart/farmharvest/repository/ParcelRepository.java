package ma.olivesmart.farmharvest.repository;

import ma.olivesmart.farmharvest.domain.Parcel;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ParcelRepository extends JpaRepository<Parcel, UUID> {
    List<Parcel> findByIdIn(List<UUID> ids);
    List<Parcel> findByFarmId(UUID farmId);
}
