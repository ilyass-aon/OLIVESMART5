package ma.olivesmart.datafeature.repository;

import ma.olivesmart.datafeature.domain.FeatureSet;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface FeatureSetRepository extends JpaRepository<FeatureSet, UUID> {}
