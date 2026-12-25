package ma.olivesmart.forecastplanning.repository;

import ma.olivesmart.forecastplanning.domain.HarvestScenario;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface HarvestScenarioRepository extends JpaRepository<HarvestScenario, UUID> {
    List<HarvestScenario> findByPlanId(UUID planId);
    void deleteByPlanId(UUID planId);
}
