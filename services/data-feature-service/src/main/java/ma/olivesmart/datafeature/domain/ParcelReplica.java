package ma.olivesmart.datafeature.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "parcel_replicas")
public class ParcelReplica {
    @Id
    @Column(name = "parcel_id")
    private UUID parcelId;

    private String name;
    private String region;
    private String variety;

    @Column(name = "irrigation_mode")
    private String irrigationMode;

    @Column(name = "tree_count")
    private Integer treeCount;

    @Column(name = "area_ha")
    private Double areaHa;

    @Column(name = "centroid_lat", nullable = false)
    private Double centroidLat;

    @Column(name = "centroid_lon", nullable = false)
    private Double centroidLon;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ParcelReplica() {}

    public ParcelReplica(UUID parcelId, String name, String region, String variety, String irrigationMode,
                         Integer treeCount, Double areaHa, Double centroidLat, Double centroidLon, Instant updatedAt) {
        this.parcelId = parcelId;
        this.name = name;
        this.region = region;
        this.variety = variety;
        this.irrigationMode = irrigationMode;
        this.treeCount = treeCount;
        this.areaHa = areaHa;
        this.centroidLat = centroidLat;
        this.centroidLon = centroidLon;
        this.updatedAt = updatedAt;
    }

    public UUID getParcelId() { return parcelId; }
    public String getName() { return name; }
    public String getRegion() { return region; }
    public String getVariety() { return variety; }
    public String getIrrigationMode() { return irrigationMode; }
    public Integer getTreeCount() { return treeCount; }
    public Double getAreaHa() { return areaHa; }
    public Double getCentroidLat() { return centroidLat; }
    public Double getCentroidLon() { return centroidLon; }
    public Instant getUpdatedAt() { return updatedAt; }
}
