package ma.olivesmart.forecastplanning.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "harvest_scenarios")
public class HarvestScenario {
    @Id
    private UUID id;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scenario_type", nullable = false, length = 20)
    private ScenarioType scenarioType;

    @Column(name = "yield_kg_ha", nullable = false)
    private Double yieldKgHa;

    @Column(name = "estimated_kg", nullable = false)
    private Double estimatedKg;

    @Column(name = "estimated_workers", nullable = false)
    private Integer estimatedWorkers;

    @Column(name = "estimated_days", nullable = false)
    private Integer estimatedDays;

    @Column(name = "logistics_notes", columnDefinition = "text")
    private String logisticsNotes;

    public HarvestScenario() {}

    public HarvestScenario(UUID id, UUID planId, ScenarioType scenarioType, Double yieldKgHa,
                           Double estimatedKg, Integer estimatedWorkers, Integer estimatedDays, String logisticsNotes) {
        this.id = id;
        this.planId = planId;
        this.scenarioType = scenarioType;
        this.yieldKgHa = yieldKgHa;
        this.estimatedKg = estimatedKg;
        this.estimatedWorkers = estimatedWorkers;
        this.estimatedDays = estimatedDays;
        this.logisticsNotes = logisticsNotes;
    }

    public UUID getId() { return id; }
    public UUID getPlanId() { return planId; }
    public ScenarioType getScenarioType() { return scenarioType; }
    public Double getYieldKgHa() { return yieldKgHa; }
    public Double getEstimatedKg() { return estimatedKg; }
    public Integer getEstimatedWorkers() { return estimatedWorkers; }
    public Integer getEstimatedDays() { return estimatedDays; }
    public String getLogisticsNotes() { return logisticsNotes; }
}
