package ma.olivesmart.datafeature.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "csv_training_rows")
public class CsvTrainingRow {
    @Id
    private UUID id;

    @Column(name = "source_file", nullable = false, length = 120)
    private String sourceFile;

    @Column(length = 80)
    private String region;

    @Column(name = "campaign_year", nullable = false)
    private Integer campaignYear;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "features_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> featuresJson;

    @Column(name = "yield_kg_ha", nullable = false)
    private Double yieldKgHa;

    @Column(name = "imported_at", nullable = false)
    private Instant importedAt;

    public CsvTrainingRow() {}

    public CsvTrainingRow(UUID id, String sourceFile, String region, Integer campaignYear,
                          Map<String, Object> featuresJson, Double yieldKgHa, Instant importedAt) {
        this.id = id;
        this.sourceFile = sourceFile;
        this.region = region;
        this.campaignYear = campaignYear;
        this.featuresJson = featuresJson;
        this.yieldKgHa = yieldKgHa;
        this.importedAt = importedAt;
    }

    public UUID getId() { return id; }
    public String getSourceFile() { return sourceFile; }
    public String getRegion() { return region; }
    public Integer getCampaignYear() { return campaignYear; }
    public Map<String, Object> getFeaturesJson() { return featuresJson; }
    public Double getYieldKgHa() { return yieldKgHa; }
    public Instant getImportedAt() { return importedAt; }
}
