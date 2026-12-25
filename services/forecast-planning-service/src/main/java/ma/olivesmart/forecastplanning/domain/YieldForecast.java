package ma.olivesmart.forecastplanning.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "yield_forecasts")
public class YieldForecast {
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

    @Column(name = "feature_set_id", nullable = false)
    private UUID featureSetId;

    private String country;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ForecastStatus status;

    @Column(name = "predicted_yield_kg_ha")
    private Double predictedYieldKgHa;

    @Column(name = "baseline_y1_kg_ha")
    private Double baselineY1KgHa;

    @Column(name = "lower_bound_90")
    private Double lowerBound90;

    @Column(name = "upper_bound_90")
    private Double upperBound90;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "shap_values_json", columnDefinition = "jsonb")
    private Map<String, Object> shapValuesJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "warnings_json", columnDefinition = "jsonb")
    private List<String> warningsJson;

    @Column(name = "model_version", length = 64)
    private String modelVersion;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public YieldForecast() {}

    public YieldForecast(UUID id, UUID parcelId, Integer campaignYear, LocalDate forecastDate,
                         Integer horizonMonths, UUID featureSetId, String country,
                         Double baselineY1KgHa, List<String> warningsJson,
                         ForecastStatus status, Instant createdAt) {
        this.id = id;
        this.parcelId = parcelId;
        this.campaignYear = campaignYear;
        this.forecastDate = forecastDate;
        this.horizonMonths = horizonMonths;
        this.featureSetId = featureSetId;
        this.country = country;
        this.baselineY1KgHa = baselineY1KgHa;
        this.warningsJson = warningsJson;
        this.status = status;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getParcelId() { return parcelId; }
    public Integer getCampaignYear() { return campaignYear; }
    public LocalDate getForecastDate() { return forecastDate; }
    public Integer getHorizonMonths() { return horizonMonths; }
    public UUID getFeatureSetId() { return featureSetId; }
    public String getCountry() { return country; }
    public ForecastStatus getStatus() { return status; }
    public void setStatus(ForecastStatus status) { this.status = status; }
    public Double getPredictedYieldKgHa() { return predictedYieldKgHa; }
    public void setPredictedYieldKgHa(Double predictedYieldKgHa) { this.predictedYieldKgHa = predictedYieldKgHa; }
    public Double getBaselineY1KgHa() { return baselineY1KgHa; }
    public void setBaselineY1KgHa(Double baselineY1KgHa) { this.baselineY1KgHa = baselineY1KgHa; }
    public Double getLowerBound90() { return lowerBound90; }
    public void setLowerBound90(Double lowerBound90) { this.lowerBound90 = lowerBound90; }
    public Double getUpperBound90() { return upperBound90; }
    public void setUpperBound90(Double upperBound90) { this.upperBound90 = upperBound90; }
    public Map<String, Object> getShapValuesJson() { return shapValuesJson; }
    public void setShapValuesJson(Map<String, Object> shapValuesJson) { this.shapValuesJson = shapValuesJson; }
    public List<String> getWarningsJson() { return warningsJson; }
    public void setWarningsJson(List<String> warningsJson) { this.warningsJson = warningsJson; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
