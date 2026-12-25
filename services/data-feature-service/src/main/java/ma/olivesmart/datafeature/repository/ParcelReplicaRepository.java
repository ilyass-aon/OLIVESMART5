package ma.olivesmart.datafeature.repository;

import ma.olivesmart.datafeature.domain.ParcelReplica;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ParcelReplicaRepository extends JpaRepository<ParcelReplica, UUID> {}
