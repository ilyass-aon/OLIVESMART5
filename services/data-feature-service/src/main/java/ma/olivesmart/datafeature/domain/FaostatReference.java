package ma.olivesmart.datafeature.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "faostat_references")
public class FaostatReference {
    @Id
    private UUID id;

    @Column(name = "country_code", nullable = false, length = 20)
    private String countryCode;

    @Column(nullable = false)
    private Integer year;

    @Column(nullable = false, length = 80)
    private String item;

    @Column(name = "yield_kg_ha")
    private Double yieldKgHa;

    @Column(name = "production_tonnes")
    private Double productionTonnes;

    public FaostatReference() {}

    public FaostatReference(UUID id, String countryCode, Integer year, String item,
                            Double yieldKgHa, Double productionTonnes) {
        this.id = id;
        this.countryCode = countryCode;
        this.year = year;
        this.item = item;
        this.yieldKgHa = yieldKgHa;
        this.productionTonnes = productionTonnes;
    }

    public UUID getId() { return id; }
    public String getCountryCode() { return countryCode; }
    public Integer getYear() { return year; }
    public String getItem() { return item; }
    public Double getYieldKgHa() { return yieldKgHa; }
    public void setYieldKgHa(Double yieldKgHa) { this.yieldKgHa = yieldKgHa; }
    public Double getProductionTonnes() { return productionTonnes; }
    public void setProductionTonnes(Double productionTonnes) { this.productionTonnes = productionTonnes; }
}
