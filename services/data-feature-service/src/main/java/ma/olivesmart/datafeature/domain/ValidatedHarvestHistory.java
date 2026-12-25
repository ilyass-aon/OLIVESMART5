package ma.olivesmart.datafeature.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "validated_harvest_history")
public class ValidatedHarvestHistory {
    @Id
    @Column(name = "harvest_id")
    private UUID harvestId;

    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;

    @Column(name = "campaign_year", nullable = false)
    private Integer campaignYear;

    @Column(name = "harvest_date", nullable = false)
    private LocalDate harvestDate;

    @Column(name = "yield_kg_ha", nullable = false)
    private Double yieldKgHa;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    public ValidatedHarvestHistory() {}

    public ValidatedHarvestHistory(UUID harvestId, UUID parcelId, Integer campaignYear,
                                   LocalDate harvestDate, Double yieldKgHa, Instant receivedAt) {
        this.harvestId = harvestId;
        this.parcelId = parcelId;
        this.campaignYear = campaignYear;
        this.harvestDate = harvestDate;
        this.yieldKgHa = yieldKgHa;
        this.receivedAt = receivedAt;
    }

    public UUID getHarvestId() { return harvestId; }
    public UUID getParcelId() { return parcelId; }
    public Integer getCampaignYear() { return campaignYear; }
    public LocalDate getHarvestDate() { return harvestDate; }
    public Double getYieldKgHa() { return yieldKgHa; }
    public Instant getReceivedAt() { return receivedAt; }
}
