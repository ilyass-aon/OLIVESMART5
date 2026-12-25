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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class FeatureEngineeringService {
    public static final String DISCLAIMER = "Estimation a l'echelle nationale, pas une mesure propre a la parcelle.";

    private final ClimateObservationRepository climateRepository;
    private final FaostatReferenceRepository faostatRepository;
    private final FeatureSetRepository featureSetRepository;
    private final ParcelReplicaRepository parcelReplicaRepository;
    private final RestClient restClient;
    private final String farmHarvestUrl;

    public FeatureEngineeringService(ClimateObservationRepository climateRepository,
                                     FaostatReferenceRepository faostatRepository,
                                     FeatureSetRepository featureSetRepository,
                                     ParcelReplicaRepository parcelReplicaRepository,
                                     RestClient.Builder restClientBuilder,
                                     @Value("${app.external.farm-harvest-url}") String farmHarvestUrl) {
        this.climateRepository = climateRepository;
        this.faostatRepository = faostatRepository;
        this.featureSetRepository = featureSetRepository;
        this.parcelReplicaRepository = parcelReplicaRepository;
        this.restClient = restClientBuilder.build();
        this.farmHarvestUrl = farmHarvestUrl;
    }

    @Transactional
    public FeatureSet buildFeatureSet(UUID parcelId, int campaignYear, int horizonMonths,
                                      String countryName, AuthPrincipal principal) {
        if (!principal.canAccessParcel(parcelId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                    "Vous n'avez pas acces a la parcelle " + parcelId);
        }

        // Verification existence parcelle (replica locale ou fallback REST farm-harvest-service)
        if (!parcelReplicaRepository.existsById(parcelId)) {
            verifyParcelViaFarmService(parcelId, principal.rawToken());
        }

        LocalDate forecastDate = DatasetCsvPipeline.forecastDateFor(campaignYear, horizonMonths);
        LocalDate seasonStart = LocalDate.of(campaignYear - 1, 11, 1);

        // Regle stricte anti-fuite : uniquement [nov N-1, forecastDate[
        List<ClimateObservation> window = climateRepository
                .findByParcelIdAndObservationDateGreaterThanEqualAndObservationDateLessThan(
                        parcelId, seasonStart, forecastDate);

        if (window.isEmpty()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "DONNEES_CLIMATIQUES_ABSENTES",
                    "Aucune observation climatique disponible entre " + seasonStart + " et " + forecastDate);
        }

        // y1 et y2 viennent TOUJOURS des rendements nationaux FAOSTAT (jamais de la parcelle)
        String country = (countryName == null || countryName.isBlank()) ? "Morocco" : countryName;
        double y1 = faostatRepository.findByCountryCodeAndYearAndItem(country, campaignYear - 1, "Olives")
                .map(FaostatReference::getYieldKgHa)
                .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "FAOSTAT_Y1_ABSENT",
                        "Rendement national FAOSTAT absent pour " + country + " " + (campaignYear - 1)));
        double y2 = faostatRepository.findByCountryCodeAndYearAndItem(country, campaignYear - 2, "Olives")
                .map(FaostatReference::getYieldKgHa)
                .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "FAOSTAT_Y2_ABSENT",
                        "Rendement national FAOSTAT absent pour " + country + " " + (campaignYear - 2)));

        Map<String, Object> features = new LinkedHashMap<>();
        features.put("pays", country);
        features.put("horizon_months", horizonMonths);
        features.put("months_count", window.size());
        features.put("t2m_mean", avg(window.stream().map(ClimateObservation::getTempMean).toList()));
        features.put("t2m_max_mean", avg(window.stream().map(ClimateObservation::getTempMax).toList()));
        features.put("t2m_min_mean", avg(window.stream().map(ClimateObservation::getTempMin).toList()));
        features.put("pluie_total_mm", sum(window.stream().map(ClimateObservation::getPrecipitationMm).toList()));
        features.put("rh2m_mean", avg(window.stream().map(ClimateObservation::getHumidity).toList()));
        features.put("rayonnement_mean", avg(window.stream().map(ClimateObservation::getSolarRadiation).toList()));
        features.put("y1_kg_ha", y1);
        features.put("y2_kg_ha", y2);

        return featureSetRepository.save(new FeatureSet(
                UUID.randomUUID(), parcelId, campaignYear, forecastDate, horizonMonths, features, Instant.now()
        ));
    }

    public FeatureSet getFeatureSet(UUID id, AuthPrincipal principal) {
        FeatureSet fs = featureSetRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "FEATURE_SET_INTROUVABLE",
                        "FeatureSet introuvable: " + id));
        if (!principal.canAccessParcel(fs.getParcelId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                    "Vous n'avez pas acces a la parcelle " + fs.getParcelId());
        }
        return fs;
    }

    private void verifyParcelViaFarmService(UUID parcelId, String rawToken) {
        restClient.get()
                .uri(farmHarvestUrl + "/api/parcels/" + parcelId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + rawToken)
                .retrieve()
                .toBodilessEntity();
    }

    private double avg(List<Double> values) {
        return Math.round(values.stream().filter(Objects::nonNull).mapToDouble(Double::doubleValue).average().orElse(0.0) * 1000.0) / 1000.0;
    }

    private double sum(List<Double> values) {
        return Math.round(values.stream().filter(Objects::nonNull).mapToDouble(Double::doubleValue).sum() * 1000.0) / 1000.0;
    }
}
