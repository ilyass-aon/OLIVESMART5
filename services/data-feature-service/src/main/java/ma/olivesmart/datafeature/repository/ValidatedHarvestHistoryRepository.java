package ma.olivesmart.datafeature.repository;

import ma.olivesmart.datafeature.domain.ValidatedHarvestHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ValidatedHarvestHistoryRepository extends JpaRepository<ValidatedHarvestHistory, UUID> {}
