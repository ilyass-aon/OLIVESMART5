package ma.olivesmart.forecastplanning.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "harvest_plans")
public class HarvestPlan {
    @Id
    private UUID id;

    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;

    @Column(name = "campaign_year", nullable = false)
    private Integer campaignYear;

    @Column(name = "forecast_id", nullable = false)
    private UUID forecastId;

    @Column(name = "area_ha", nullable = false)
    private Double areaHa;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public HarvestPlan() {}

    public HarvestPlan(UUID id, UUID parcelId, Integer campaignYear, UUID forecastId, Double areaHa, Instant createdAt) {
        this.id = id;
        this.parcelId = parcelId;
        this.campaignYear = campaignYear;
        this.forecastId = forecastId;
        this.areaHa = areaHa;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getParcelId() { return parcelId; }
    public Integer getCampaignYear() { return campaignYear; }
    public UUID getForecastId() { return forecastId; }
    public void setForecastId(UUID forecastId) { this.forecastId = forecastId; }
    public Double getAreaHa() { return areaHa; }
    public void setAreaHa(Double areaHa) { this.areaHa = areaHa; }
    public Instant getCreatedAt() { return createdAt; }
}
