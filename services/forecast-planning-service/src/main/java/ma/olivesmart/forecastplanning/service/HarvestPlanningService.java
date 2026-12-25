package ma.olivesmart.forecastplanning.service;

import ma.olivesmart.forecastplanning.domain.*;
import ma.olivesmart.forecastplanning.messaging.HarvestValidatedEvent;
import ma.olivesmart.forecastplanning.repository.HarvestPlanRepository;
import ma.olivesmart.forecastplanning.repository.HarvestScenarioRepository;
import ma.olivesmart.forecastplanning.repository.YieldForecastRepository;
import ma.olivesmart.forecastplanning.security.AuthPrincipal;
import ma.olivesmart.forecastplanning.web.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;
import java.util.*;

@Service
public class HarvestPlanningService {
    private final HarvestPlanRepository planRepository;
    private final HarvestScenarioRepository scenarioRepository;
    private final YieldForecastRepository forecastRepository;
    private final NotificationService notificationService;
    private final RestClient restClient;
    private final String farmHarvestUrl;
    private final double kgPerWorkerDay;
    private final double kgPerWorkerHour;
    private final double gapThresholdPct;

    public HarvestPlanningService(HarvestPlanRepository planRepository,
                                  HarvestScenarioRepository scenarioRepository,
                                  YieldForecastRepository forecastRepository,
                                  NotificationService notificationService,
                                  RestClient.Builder restClientBuilder,
                                  @Value("${app.external.farm-harvest-url}") String farmHarvestUrl,
                                  @Value("${app.planning.kg-per-worker-day:800}") double kgPerWorkerDay,
                                  @Value("${app.planning.kg-per-worker-hour:80}") double kgPerWorkerHour,
                                  @Value("${app.planning.gap-threshold-pct:15.0}") double gapThresholdPct) {
        this.planRepository = planRepository;
        this.scenarioRepository = scenarioRepository;
        this.forecastRepository = forecastRepository;
        this.notificationService = notificationService;
        this.restClient = restClientBuilder.build();
        this.farmHarvestUrl = farmHarvestUrl;
        this.kgPerWorkerDay = kgPerWorkerDay;
        this.kgPerWorkerHour = kgPerWorkerHour;
        this.gapThresholdPct = gapThresholdPct;
    }

    @Transactional
    public PlanWithScenarios generatePlan(UUID parcelId, int campaignYear, UUID forecastId, AuthPrincipal principal) {
        YieldForecast forecast = forecastRepository.findById(forecastId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PREVISION_INTROUVABLE",
                        "Prevision introuvable: " + forecastId));
        if (forecast.getStatus() != ForecastStatus.TERMINE) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "PREVISION_NON_TERMINEE",
                    "La prevision doit etre au statut TERMINE pour generer un plan");
        }

        double areaHa = fetchParcelAreaHa(parcelId, principal.rawToken());

        HarvestPlan plan = planRepository.findByParcelIdAndCampaignYear(parcelId, campaignYear)
                .map(existing -> {
                    existing.setForecastId(forecastId);
                    existing.setAreaHa(areaHa);
                    scenarioRepository.deleteByPlanId(existing.getId());
                    return planRepository.save(existing);
                })
                .orElseGet(() -> planRepository.save(new HarvestPlan(
                        UUID.randomUUID(), parcelId, campaignYear, forecastId, areaHa, Instant.now()
                )));

        List<HarvestScenario> scenarios = List.of(
                buildScenario(plan.getId(), ScenarioType.PRUDENT, forecast.getLowerBound90(), areaHa,
                        "Dimensionnement minimal (borne basse IC 90%)."),
                buildScenario(plan.getId(), ScenarioType.MEDIAN, forecast.getPredictedYieldKgHa(), areaHa,
                        "Dimensionnement central base sur la prevision XGBoost."),
                buildScenario(plan.getId(), ScenarioType.OPTIMISTE, forecast.getUpperBound90(), areaHa,
                        "Dimensionnement haut (borne haute IC 90%).")
        );
        List<HarvestScenario> savedScenarios = scenarioRepository.saveAll(scenarios);
        return new PlanWithScenarios(plan, savedScenarios);
    }

    public List<PlanWithScenarios> getPlansByCampaign(int campaignYear, UUID parcelId, AuthPrincipal principal) {
        if (parcelId != null && !principal.canAccessParcel(parcelId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                    "Vous n'avez pas acces a la parcelle " + parcelId);
        }
        List<HarvestPlan> plans;
        if (parcelId != null) {
            plans = planRepository.findByParcelIdAndCampaignYear(parcelId, campaignYear)
                    .map(List::of).orElse(List.of());
        } else if (principal.canAccessAllParcels()) {
            plans = planRepository.findByCampaignYear(campaignYear);
        } else {
            List<UUID> allowed = principal.allowedParcelUuids();
            plans = allowed.isEmpty() ? List.of() : planRepository.findByCampaignYearAndParcelIdIn(campaignYear, allowed);
        }
        return plans.stream()
                .map(p -> new PlanWithScenarios(p, scenarioRepository.findByPlanId(p.getId())))
                .toList();
    }

    @Transactional
    public void handleHarvestValidated(HarvestValidatedEvent event) {
        Optional<YieldForecast> optForecast = forecastRepository
                .findTopByParcelIdAndCampaignYearOrderByCreatedAtDesc(event.parcelId(), event.campaignYear());
        if (optForecast.isEmpty()) {
            return;
        }
        YieldForecast forecast = optForecast.get();
        if (forecast.getStatus() != ForecastStatus.TERMINE || forecast.getPredictedYieldKgHa() == null
                || forecast.getPredictedYieldKgHa() <= 0.0) {
            return;
        }

        double predicted = forecast.getPredictedYieldKgHa();
        double actual = event.yieldKgHa();
        double gapPct = Math.abs(actual - predicted) / predicted * 100.0;

        if (gapPct > gapThresholdPct) {
            String title = String.format("Ecart prevu/reel de %.1f%% (%d)", gapPct, event.campaignYear());
            String message = String.format(
                    "Rendement reel valide: %.1f kg/ha vs estimation nationale prevue: %.1f kg/ha (seuil: %.1f%%).",
                    actual, predicted, gapThresholdPct);
            notificationService.createIdempotent(
                    null, event.parcelId(), "PLAN_GAP_DETECTED",
                    title, message, "gap:" + event.harvestId()
            );
        }
    }

    public HarvestScenario buildScenario(UUID planId, ScenarioType type, double yieldKgHa,
                                         double areaHa, String notes) {
        double safeYield = Math.max(0.0, yieldKgHa);
        double estimatedKg = Math.round(safeYield * areaHa * 100.0) / 100.0;
        int workers;
        int days;
        if (estimatedKg == 0.0) {
            workers = 0;
            days = 0;
        } else {
            workers = (int) Math.ceil(estimatedKg / kgPerWorkerDay);
            days = (int) Math.ceil(estimatedKg / (workers * kgPerWorkerHour));
        }
        return new HarvestScenario(UUID.randomUUID(), planId, type, safeYield, estimatedKg, workers, days, notes);
    }

    @SuppressWarnings("unchecked")
    private double fetchParcelAreaHa(UUID parcelId, String rawToken) {
        try {
            Map<String, Object> parcel = restClient.get()
                    .uri(farmHarvestUrl + "/api/parcels/" + parcelId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + rawToken)
                    .retrieve()
                    .body(Map.class);
            if (parcel == null || !(parcel.get("areaHa") instanceof Number n)) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "FARM_HARVEST_INVALIDE",
                        "Reponse parcelle invalide (areaHa manquant)");
            }
            return n.doubleValue();
        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "FARM_HARVEST_INDISPONIBLE",
                    "Impossible de lire areaHa sur farm-harvest-service: " + ex.getMessage());
        }
    }

    public record PlanWithScenarios(HarvestPlan plan, List<HarvestScenario> scenarios) {}
}
