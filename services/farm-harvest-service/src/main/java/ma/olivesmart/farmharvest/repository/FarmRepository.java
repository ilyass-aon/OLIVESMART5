package ma.olivesmart.farmharvest.repository;

import ma.olivesmart.farmharvest.domain.Farm;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface FarmRepository extends JpaRepository<Farm, UUID> {
    List<Farm> findByIdIn(List<UUID> ids);
}
