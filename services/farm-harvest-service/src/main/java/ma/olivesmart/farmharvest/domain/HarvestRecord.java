package ma.olivesmart.farmharvest.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "harvest_records")
public class HarvestRecord {
    @Id
    private UUID id;

    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;

    @Column(name = "campaign_year", nullable = false)
    private Integer campaignYear;

    @Column(name = "harvest_date", nullable = false)
    private LocalDate harvestDate;

    @Column(name = "quantity_kg", nullable = false)
    private Double quantityKg;

    @Column(name = "yield_kg_ha", nullable = false)
    private Double yieldKgHa;

    @Enumerated(EnumType.STRING)
    @Column(name = "plausibility_status", nullable = false, length = 20)
    private PlausibilityStatus plausibilityStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "validation_status", nullable = false, length = 20)
    private ValidationStatus validationStatus;

    @Column(name = "validated_by")
    private UUID validatedBy;

    @Column(name = "validated_at")
    private Instant validatedAt;

    @Column(columnDefinition = "text")
    private String comment;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public HarvestRecord() {}

    public HarvestRecord(UUID id, UUID parcelId, Integer campaignYear, LocalDate harvestDate,
                         Double quantityKg, Double yieldKgHa, PlausibilityStatus plausibilityStatus,
                         ValidationStatus validationStatus, Instant createdAt) {
        this.id = id;
        this.parcelId = parcelId;
        this.campaignYear = campaignYear;
        this.harvestDate = harvestDate;
        this.quantityKg = quantityKg;
        this.yieldKgHa = yieldKgHa;
        this.plausibilityStatus = plausibilityStatus;
        this.validationStatus = validationStatus;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getParcelId() { return parcelId; }
    public Integer getCampaignYear() { return campaignYear; }
    public LocalDate getHarvestDate() { return harvestDate; }
    public Double getQuantityKg() { return quantityKg; }
    public Double getYieldKgHa() { return yieldKgHa; }
    public PlausibilityStatus getPlausibilityStatus() { return plausibilityStatus; }
    public ValidationStatus getValidationStatus() { return validationStatus; }
    public void setValidationStatus(ValidationStatus validationStatus) { this.validationStatus = validationStatus; }
    public UUID getValidatedBy() { return validatedBy; }
    public void setValidatedBy(UUID validatedBy) { this.validatedBy = validatedBy; }
    public Instant getValidatedAt() { return validatedAt; }
    public void setValidatedAt(Instant validatedAt) { this.validatedAt = validatedAt; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public Instant getCreatedAt() { return createdAt; }
}
