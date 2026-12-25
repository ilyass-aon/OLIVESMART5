package ma.olivesmart.forecastplanning.repository;

import ma.olivesmart.forecastplanning.domain.YieldForecast;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface YieldForecastRepository extends JpaRepository<YieldForecast, UUID> {
    List<YieldForecast> findByParcelId(UUID parcelId);
    List<YieldForecast> findByParcelIdIn(List<UUID> parcelIds);
    Optional<YieldForecast> findTopByParcelIdAndCampaignYearOrderByCreatedAtDesc(UUID parcelId, Integer campaignYear);
}
