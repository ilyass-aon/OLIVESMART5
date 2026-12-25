package ma.olivesmart.forecastplanning.repository;

import ma.olivesmart.forecastplanning.domain.HarvestPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HarvestPlanRepository extends JpaRepository<HarvestPlan, UUID> {
    Optional<HarvestPlan> findByParcelIdAndCampaignYear(UUID parcelId, Integer campaignYear);
    List<HarvestPlan> findByCampaignYear(Integer campaignYear);
    List<HarvestPlan> findByCampaignYearAndParcelIdIn(Integer campaignYear, List<UUID> parcelIds);
}
