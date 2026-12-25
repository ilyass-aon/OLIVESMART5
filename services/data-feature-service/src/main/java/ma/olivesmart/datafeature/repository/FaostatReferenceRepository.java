package ma.olivesmart.datafeature.repository;

import ma.olivesmart.datafeature.domain.FaostatReference;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface FaostatReferenceRepository extends JpaRepository<FaostatReference, UUID> {
    Optional<FaostatReference> findByCountryCodeAndYearAndItem(String countryCode, Integer year, String item);
}
