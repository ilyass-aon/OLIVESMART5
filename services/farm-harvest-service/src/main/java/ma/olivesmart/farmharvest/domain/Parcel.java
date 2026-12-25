package ma.olivesmart.farmharvest.domain;

import jakarta.persistence.*;
import org.locationtech.jts.geom.Polygon;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "parcels")
public class Parcel {
    @Id
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 60)
    private String variety;

    @Enumerated(EnumType.STRING)
    @Column(name = "irrigation_mode", nullable = false, length = 30)
    private IrrigationMode irrigationMode;

    @Column(name = "tree_count", nullable = false)
    private Integer treeCount;

    @Column(name = "area_ha", nullable = false)
    private Double areaHa;

    @Column(nullable = false, columnDefinition = "geometry(Polygon,4326)")
    private Polygon geometry;

    @Column(name = "centroid_lat", nullable = false)
    private Double centroidLat;

    @Column(name = "centroid_lon", nullable = false)
    private Double centroidLon;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Parcel() {}

    public Parcel(UUID id, UUID farmId, String name, String variety, IrrigationMode irrigationMode,
                  Integer treeCount, Double areaHa, Polygon geometry,
                  Double centroidLat, Double centroidLon, Instant updatedAt) {
        this.id = id;
        this.farmId = farmId;
        this.name = name;
        this.variety = variety;
        this.irrigationMode = irrigationMode;
        this.treeCount = treeCount;
        this.areaHa = areaHa;
        this.geometry = geometry;
        this.centroidLat = centroidLat;
        this.centroidLon = centroidLon;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getFarmId() { return farmId; }
    public void setFarmId(UUID farmId) { this.farmId = farmId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getVariety() { return variety; }
    public void setVariety(String variety) { this.variety = variety; }
    public IrrigationMode getIrrigationMode() { return irrigationMode; }
    public void setIrrigationMode(IrrigationMode irrigationMode) { this.irrigationMode = irrigationMode; }
    public Integer getTreeCount() { return treeCount; }
    public void setTreeCount(Integer treeCount) { this.treeCount = treeCount; }
    public Double getAreaHa() { return areaHa; }
    public void setAreaHa(Double areaHa) { this.areaHa = areaHa; }
    public Polygon getGeometry() { return geometry; }
    public void setGeometry(Polygon geometry) { this.geometry = geometry; }
    public Double getCentroidLat() { return centroidLat; }
    public void setCentroidLat(Double centroidLat) { this.centroidLat = centroidLat; }
    public Double getCentroidLon() { return centroidLon; }
    public void setCentroidLon(Double centroidLon) { this.centroidLon = centroidLon; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
