package ma.olivesmart.farmharvest.repository;

import ma.olivesmart.farmharvest.domain.UserParcel;
import ma.olivesmart.farmharvest.domain.UserParcelId;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface UserParcelRepository extends JpaRepository<UserParcel, UserParcelId> {
    List<UserParcel> findByUserId(UUID userId);
}
