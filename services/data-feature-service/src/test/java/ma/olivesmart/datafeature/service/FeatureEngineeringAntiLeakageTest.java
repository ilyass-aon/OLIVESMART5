package ma.olivesmart.datafeature.service;

import ma.olivesmart.datafeature.domain.ClimateObservation;
import ma.olivesmart.datafeature.domain.FaostatReference;
import ma.olivesmart.datafeature.domain.FeatureSet;
import ma.olivesmart.datafeature.repository.ClimateObservationRepository;
import ma.olivesmart.datafeature.repository.FaostatReferenceRepository;
import ma.olivesmart.datafeature.repository.FeatureSetRepository;
import ma.olivesmart.datafeature.repository.ParcelReplicaRepository;
import ma.olivesmart.datafeature.security.AuthPrincipal;
import ma.olivesmart.datafeature.web.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Tests unitaires anti-fuite et droits parcel_ids.
 * Donnees utilisees : [SYNTHETIC_TEST_DATA].
 */
class FeatureEngineeringAntiLeakageTest {

    @Test
    void buildFeatureSet_usesFixedForecastDateAndFaostatNationalLags() {
        var climateRepo = mock(ClimateObservationRepository.class);
        var faoRepo = mock(FaostatReferenceRepository.class);
        var fsRepo = mock(FeatureSetRepository.class);
        var replicaRepo = mock(ParcelReplicaRepository.class);

        UUID parcelId = UUID.randomUUID();
        AuthPrincipal farmer = new AuthPrincipal(UUID.randomUUID(), "farmer1", "AGRICULTEUR",
                List.of(parcelId.toString()), "tok");

        when(replicaRepo.existsById(parcelId)).thenReturn(true);
        when(climateRepo.findByParcelIdAndObservationDateGreaterThanEqualAndObservationDateLessThan(
                parcelId, LocalDate.of(2025, 11, 1), LocalDate.of(2026, 5, 1)))
                .thenReturn(List.of(
                        new ClimateObservation(UUID.randomUUID(), parcelId, LocalDate.of(2025, 11, 1),
                                15.0, 10.0, 20.0, 50.0, 12.0, 70.0, "NASA_POWER"),
                        new ClimateObservation(UUID.randomUUID(), parcelId, LocalDate.of(2026, 4, 1),
                                20.0, 14.0, 26.0, 30.0, 20.0, 60.0, "NASA_POWER")
                ));
        when(faoRepo.findByCountryCodeAndYearAndItem("Morocco", 2025, "Olives"))
                .thenReturn(Optional.of(new FaostatReference(UUID.randomUUID(), "Morocco", 2025, "Olives", 1400.0, null)));
        when(faoRepo.findByCountryCodeAndYearAndItem("Morocco", 2024, "Olives"))
                .thenReturn(Optional.of(new FaostatReference(UUID.randomUUID(), "Morocco", 2024, "Olives", 1200.0, null)));
        when(fsRepo.save(any(FeatureSet.class))).thenAnswer(inv -> inv.getArgument(0));

        FeatureEngineeringService svc = new FeatureEngineeringService(
                climateRepo, faoRepo, fsRepo, replicaRepo, RestClient.builder(), "http://farm-harvest-service:8081");

        FeatureSet fs = svc.buildFeatureSet(parcelId, 2026, 6, "Morocco", farmer);

        assertEquals(LocalDate.of(2026, 5, 1), fs.getForecastDate());
        assertEquals(80.0, (Double) fs.getFeaturesJson().get("pluie_total_mm"), 0.01);
        assertEquals(1400.0, (Double) fs.getFeaturesJson().get("y1_kg_ha"), 0.01);
        assertEquals(1200.0, (Double) fs.getFeaturesJson().get("y2_kg_ha"), 0.01);
        assertEquals(2, fs.getFeaturesJson().get("months_count"));
    }

    @Test
    void buildFeatureSet_farmerDeniedOnOtherParcel() {
        var svc = new FeatureEngineeringService(
                mock(ClimateObservationRepository.class),
                mock(FaostatReferenceRepository.class),
                mock(FeatureSetRepository.class),
                mock(ParcelReplicaRepository.class),
                RestClient.builder(),
                "http://farm-harvest-service:8081");

        AuthPrincipal farmer = new AuthPrincipal(UUID.randomUUID(), "farmer1", "AGRICULTEUR",
                List.of(UUID.randomUUID().toString()), "tok");

        ApiException ex = assertThrows(ApiException.class,
                () -> svc.buildFeatureSet(UUID.randomUUID(), 2026, 6, "Morocco", farmer));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }
}
