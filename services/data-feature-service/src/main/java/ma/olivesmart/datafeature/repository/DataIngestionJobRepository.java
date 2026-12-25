package ma.olivesmart.datafeature.repository;

import ma.olivesmart.datafeature.domain.DataIngestionJob;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface DataIngestionJobRepository extends JpaRepository<DataIngestionJob, UUID> {}
