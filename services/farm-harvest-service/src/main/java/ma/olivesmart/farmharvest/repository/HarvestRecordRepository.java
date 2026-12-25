package ma.olivesmart.farmharvest.repository;

import ma.olivesmart.farmharvest.domain.HarvestRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface HarvestRecordRepository extends JpaRepository<HarvestRecord, UUID> {
    List<HarvestRecord> findByParcelId(UUID parcelId);
    List<HarvestRecord> findByParcelIdIn(List<UUID> parcelIds);
}
