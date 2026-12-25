package ma.olivesmart.datafeature.repository;

import ma.olivesmart.datafeature.domain.ClimateObservation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClimateObservationRepository extends JpaRepository<ClimateObservation, UUID> {
    Optional<ClimateObservation> findByParcelIdAndObservationDateAndSource(UUID parcelId, LocalDate observationDate, String source);
    List<ClimateObservation> findByParcelIdAndObservationDateGreaterThanEqualAndObservationDateLessThan(
            UUID parcelId, LocalDate startInclusive, LocalDate endExclusive);
}
