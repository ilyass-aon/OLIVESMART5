package ma.olivesmart.datafeature.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "climate_observations")
public class ClimateObservation {
    @Id
    private UUID id;

    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;

    @Column(name = "observation_date", nullable = false)
    private LocalDate observationDate;

    @Column(name = "temp_mean")
    private Double tempMean;

    @Column(name = "temp_min")
    private Double tempMin;

    @Column(name = "temp_max")
    private Double tempMax;

    @Column(name = "precipitation_mm")
    private Double precipitationMm;

    @Column(name = "solar_radiation")
    private Double solarRadiation;

    private Double humidity;

    @Column(nullable = false, length = 20)
    private String source;

    public ClimateObservation() {}

    public ClimateObservation(UUID id, UUID parcelId, LocalDate observationDate, Double tempMean, Double tempMin,
                              Double tempMax, Double precipitationMm, Double solarRadiation, Double humidity, String source) {
        this.id = id;
        this.parcelId = parcelId;
        this.observationDate = observationDate;
        this.tempMean = tempMean;
        this.tempMin = tempMin;
        this.tempMax = tempMax;
        this.precipitationMm = precipitationMm;
        this.solarRadiation = solarRadiation;
        this.humidity = humidity;
        this.source = source;
    }

    public UUID getId() { return id; }
    public UUID getParcelId() { return parcelId; }
    public LocalDate getObservationDate() { return observationDate; }
    public Double getTempMean() { return tempMean; }
    public Double getTempMin() { return tempMin; }
    public Double getTempMax() { return tempMax; }
    public Double getPrecipitationMm() { return precipitationMm; }
    public Double getSolarRadiation() { return solarRadiation; }
    public Double getHumidity() { return humidity; }
    public String getSource() { return source; }
}
