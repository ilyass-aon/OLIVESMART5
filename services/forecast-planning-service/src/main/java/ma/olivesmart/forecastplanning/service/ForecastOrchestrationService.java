package ma.olivesmart.forecastplanning.service;

import ma.olivesmart.forecastplanning.domain.ForecastStatus;
import ma.olivesmart.forecastplanning.domain.YieldForecast;
import ma.olivesmart.forecastplanning.messaging.ForecastCompletedEvent;
import ma.olivesmart.forecastplanning.messaging.ForecastRequestedEvent;
import ma.olivesmart.forecastplanning.repository.YieldForecastRepository;
import ma.olivesmart.forecastplanning.security.AuthPrincipal;
import ma.olivesmart.forecastplanning.web.ApiException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class ForecastOrchestrationService {
    public static final String DISCLAIMER = "Estimation a l'echelle nationale, pas une mesure propre a la parcelle.";

    private final YieldForecastRepository forecastRepository;
    private final NotificationService notificationService;
    private final ModelWarningsCalculator warningsCalculator;
    private final RabbitTemplate rabbitTemplate;
    private final RestClient restClient;
    private final String dataFeatureUrl;
    private final String mlWorkerUrl;
    private final String exchange;

    public ForecastOrchestrationService(YieldForecastRepository forecastRepository,
                                        NotificationService notificationService,
                                        ModelWarningsCalculator warningsCalculator,
                                        RabbitTemplate rabbitTemplate,
                                        RestClient.Builder restClientBuilder,
                                        @Value("${app.external.data-feature-url}") String dataFeatureUrl,
                                        @Value("${app.external.ml-worker-url}") String mlWorkerUrl,
                                        @Value("${app.rabbitmq.exchange:olive.events}") String exchange) {
        this.forecastRepository = forecastRepository;
        this.notificationService = notificationService;
        this.warningsCalculator = warningsCalculator;
        this.rabbitTemplate = rabbitTemplate;
        this.restClient = restClientBuilder.build();
        this.dataFeatureUrl = dataFeatureUrl;
        this.mlWorkerUrl = mlWorkerUrl;
        this.exchange = exchange;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public YieldForecast requestForecast(UUID parcelId, int campaignYear, int horizonMonths,
                                         String country, AuthPrincipal principal) {
        if (!principal.canAccessParcel(parcelId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                    "Vous n'avez pas acces a la parcelle " + parcelId);
        }

        String resolvedCountry = (country == null || country.isBlank()) ? "Morocco" : country;

        // 1. Assembler les features anti-fuite via data-feature-service
        Map<String, Object> fsResponse;
        try {
            fsResponse = restClient.post()
                    .uri(dataFeatureUrl + "/api/feature-sets")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + principal.rawToken())
                    .body(Map.of(
                            "parcelId", parcelId.toString(),
                            "campaignYear", campaignYear,
                            "horizonMonths", horizonMonths,
                            "country", resolvedCountry
                    ))
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "DATA_FEATURE_INDISPONIBLE",
                    "Impossible d'assembler le FeatureSet: " + ex.getMessage());
        }
        if (fsResponse == null || !fsResponse.containsKey("id") || !fsResponse.containsKey("features")) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "DATA_FEATURE_INVALIDE",
                    "Reponse FeatureSet invalide");
        }

        UUID featureSetId = UUID.fromString(String.valueOf(fsResponse.get("id")));
        LocalDate forecastDate = LocalDate.parse(String.valueOf(fsResponse.get("forecastDate")));
        Map<String, Object> features = (Map<String, Object>) fsResponse.get("features");
        Double baselineY1 = features.get("y1_kg_ha") instanceof Number n ? n.doubleValue() : null;

        // 2. Recuperer les metriques du modele actif et calculer les avertissements dynamiquement
        Map<String, Object> activeMetrics = fetchActiveMetrics(principal.rawToken());
        List<String> warnings = warningsCalculator.computeWarnings(activeMetrics, resolvedCountry);

        // 3. Creer la prevision EN_ATTENTE
        Instant now = Instant.now();
        YieldForecast forecast = forecastRepository.save(new YieldForecast(
                UUID.randomUUID(), parcelId, campaignYear, forecastDate, horizonMonths,
                featureSetId, resolvedCountry, baselineY1, warnings, ForecastStatus.EN_ATTENTE, now
        ));

        // 4. Publier forecast.requested vers yield-ml-worker
        rabbitTemplate.convertAndSend(exchange, "forecast.requested", new ForecastRequestedEvent(
                UUID.randomUUID(), now, forecast.getId(), parcelId, campaignYear, horizonMonths, features
        ));
        return forecast;
    }

    @Transactional
    public void handleForecastCompleted(ForecastCompletedEvent event) {
        Optional<YieldForecast> opt = forecastRepository.findById(event.forecastId());
        if (opt.isEmpty()) {
            return;
        }
        YieldForecast forecast = opt.get();
        // Idempotence : si deja TERMINE ou ECHEC, ne rien re-ecrire
        if (forecast.getStatus() != ForecastStatus.EN_ATTENTE) {
            return;
        }

        ForecastStatus status = "TERMINE".equals(event.status()) ? ForecastStatus.TERMINE : ForecastStatus.ECHEC;
        forecast.setStatus(status);
        forecast.setPredictedYieldKgHa(event.predictedYieldKgHa());
        forecast.setLowerBound90(event.lowerBound90());
        forecast.setUpperBound90(event.upperBound90());
        forecast.setShapValuesJson(event.shapValues());
        forecast.setModelVersion(event.modelVersion());
        forecast.setErrorMessage(event.errorMessage());
        forecast.setCompletedAt(Instant.now());
        forecastRepository.save(forecast);

        String title = status == ForecastStatus.TERMINE
                ? "Prevision terminee (" + forecast.getCampaignYear() + ")"
                : "Echec de prevision (" + forecast.getCampaignYear() + ")";
        String message = status == ForecastStatus.TERMINE
                ? String.format("Estimation nationale: %.1f kg/ha (IC 90%%: [%.1f ; %.1f]). Baseline y1: %s kg/ha.",
                event.predictedYieldKgHa(), event.lowerBound90(), event.upperBound90(),
                forecast.getBaselineY1KgHa() != null ? String.format("%.1f", forecast.getBaselineY1KgHa()) : "N/A")
                : "Erreur ML: " + event.errorMessage();

        notificationService.createIdempotent(
                null, forecast.getParcelId(), "FORECAST_" + status.name(),
                title, message, "forecast:" + forecast.getId() + ":" + status.name()
        );
    }

    public YieldForecast getForecast(UUID id, AuthPrincipal principal) {
        YieldForecast f = forecastRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PREVISION_INTROUVABLE",
                        "Prevision introuvable: " + id));
        if (!principal.canAccessParcel(f.getParcelId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                    "Vous n'avez pas acces a la parcelle " + f.getParcelId());
        }
        return f;
    }

    public List<YieldForecast> listForecasts(UUID parcelId, AuthPrincipal principal) {
        if (parcelId != null) {
            if (!principal.canAccessParcel(parcelId)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                        "Vous n'avez pas acces a la parcelle " + parcelId);
            }
            return forecastRepository.findByParcelId(parcelId);
        }
        if (principal.canAccessAllParcels()) {
            return forecastRepository.findAll();
        }
        List<UUID> allowed = principal.allowedParcelUuids();
        return allowed.isEmpty() ? List.of() : forecastRepository.findByParcelIdIn(allowed);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fetchActiveMetrics(String rawToken) {
        try {
            return restClient.get()
                    .uri(mlWorkerUrl + "/ml/metrics")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + rawToken)
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientException ex) {
            return Map.of();
        }
    }
}
