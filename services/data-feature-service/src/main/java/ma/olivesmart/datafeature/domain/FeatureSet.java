package ma.olivesmart.datafeature.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "feature_sets")
public class FeatureSet {
    @Id
    private UUID id;

    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;

    @Column(name = "campaign_year", nullable = false)
    private Integer campaignYear;

    @Column(name = "forecast_date", nullable = false)
    private LocalDate forecastDate;

    @Column(name = "horizon_months", nullable = false)
    private Integer horizonMonths;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "features_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> featuresJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public FeatureSet() {}

    public FeatureSet(UUID id, UUID parcelId, Integer campaignYear, LocalDate forecastDate,
                      Integer horizonMonths, Map<String, Object> featuresJson, Instant createdAt) {
        this.id = id;
        this.parcelId = parcelId;
        this.campaignYear = campaignYear;
        this.forecastDate = forecastDate;
        this.horizonMonths = horizonMonths;
        this.featuresJson = featuresJson;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getParcelId() { return parcelId; }
    public Integer getCampaignYear() { return campaignYear; }
    public LocalDate getForecastDate() { return forecastDate; }
    public Integer getHorizonMonths() { return horizonMonths; }
    public Map<String, Object> getFeaturesJson() { return featuresJson; }
    public Instant getCreatedAt() { return createdAt; }
}
