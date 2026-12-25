package ma.olivesmart.forecastplanning.service;

import ma.olivesmart.forecastplanning.domain.*;
import ma.olivesmart.forecastplanning.messaging.ForecastCompletedEvent;
import ma.olivesmart.forecastplanning.messaging.HarvestValidatedEvent;
import ma.olivesmart.forecastplanning.repository.HarvestPlanRepository;
import ma.olivesmart.forecastplanning.repository.HarvestScenarioRepository;
import ma.olivesmart.forecastplanning.repository.NotificationRepository;
import ma.olivesmart.forecastplanning.repository.YieldForecastRepository;
import ma.olivesmart.forecastplanning.security.AuthPrincipal;
import ma.olivesmart.forecastplanning.web.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Tests unitaires P2/P3/Alertes/Avertissements dynamiques.
 * Donnees utilisees : [SYNTHETIC_TEST_DATA].
 */
class ForecastAndPlanningServiceTest {

    @Test
    void warningsCalculator_computesDynamicWarningsFromMetrics() {
        ModelWarningsCalculator calc = new ModelWarningsCalculator();
        Map<String, Object> metrics = Map.of(
                "mae", 545.8,
                "baselineY1Mae", 498.0,
                "rmse", 801.5,
                "baselineY1Rmse", 737.7,
                "actualCoverage90", 0.8435,
                "byCountry", Map.of(
                        "Egypt", Map.of("actualCoverage90", 0.20, "mae", 1653.1, "baselineY1Mae", 729.6)
                )
        );
        List<String> warnings = calc.computeWarnings(metrics, "Egypt");
        assertTrue(warnings.stream().anyMatch(w -> w.contains("545.8") || w.contains("545,8")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("84.4%") || w.contains("84,4%")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("Egypt") && (w.contains("20.0%") || w.contains("20,0%"))));
    }

    @Test
    void handleForecastCompleted_transitionsToTermineAndIsIdempotent() {
        var forecastRepo = mock(YieldForecastRepository.class);
        var notifRepo = mock(NotificationRepository.class);
        var notifSvc = new NotificationService(notifRepo);
        var svc = new ForecastOrchestrationService(
                forecastRepo, notifSvc, new ModelWarningsCalculator(), mock(RabbitTemplate.class),
                RestClient.builder(), "http://data-feature:8082", "http://ml-worker:8090", "olive.events");

        UUID forecastId = UUID.randomUUID();
        UUID parcelId = UUID.randomUUID();
        YieldForecast f = new YieldForecast(forecastId, parcelId, 2026, LocalDate.of(2026, 5, 1),
                6, UUID.randomUUID(), "Morocco", 1318.4, List.of(), ForecastStatus.EN_ATTENTE, Instant.now());

        when(forecastRepo.findById(forecastId)).thenReturn(Optional.of(f));
        when(notifRepo.existsByIdempotencyKey("forecast:" + forecastId + ":TERMINE")).thenReturn(false, true);

        ForecastCompletedEvent evt = new ForecastCompletedEvent(
                UUID.randomUUID(), Instant.now(), forecastId, parcelId, "TERMINE",
                1542.5, 397.5, 2687.5, Map.of("y1_kg_ha", -311.0), "xgb-v1", null);

        // Premier message : passe a TERMINE + cree 1 notification
        svc.handleForecastCompleted(evt);
        assertEquals(ForecastStatus.TERMINE, f.getStatus());
        assertEquals(1542.5, f.getPredictedYieldKgHa());
        verify(notifRepo, times(1)).save(any(Notification.class));

        // Second message (doublon) : ignore (idempotence)
        svc.handleForecastCompleted(evt);
        verify(notifRepo, times(1)).save(any(Notification.class));
    }

    @Test
    void handleForecastCompleted_transitionsToEchec() {
        var forecastRepo = mock(YieldForecastRepository.class);
        var notifRepo = mock(NotificationRepository.class);
        var notifSvc = new NotificationService(notifRepo);
        var svc = new ForecastOrchestrationService(
                forecastRepo, notifSvc, new ModelWarningsCalculator(), mock(RabbitTemplate.class),
                RestClient.builder(), "http://data-feature:8082", "http://ml-worker:8090", "olive.events");

        UUID forecastId = UUID.randomUUID();
        UUID parcelId = UUID.randomUUID();
        YieldForecast f = new YieldForecast(forecastId, parcelId, 2026, LocalDate.of(2026, 5, 1),
                6, UUID.randomUUID(), "Morocco", 1318.4, List.of(), ForecastStatus.EN_ATTENTE, Instant.now());

        when(forecastRepo.findById(forecastId)).thenReturn(Optional.of(f));

        svc.handleForecastCompleted(new ForecastCompletedEvent(
                UUID.randomUUID(), Instant.now(), forecastId, parcelId, "ECHEC",
                null, null, null, null, null, "Aucun modele XGBoost charge"));

        assertEquals(ForecastStatus.ECHEC, f.getStatus());
        assertEquals("Aucun modele XGBoost charge", f.getErrorMessage());
        verify(notifRepo, times(1)).save(any(Notification.class));
    }

    @Test
    void buildScenario_computesWorkersAndDaysAndHandlesZero() {
        var svc = new HarvestPlanningService(
                mock(HarvestPlanRepository.class),
                mock(HarvestScenarioRepository.class),
                mock(YieldForecastRepository.class),
                mock(NotificationService.class),
                RestClient.builder(),
                "http://farm:8081", 800.0, 80.0, 15.0);

        UUID planId = UUID.randomUUID();
        HarvestScenario zero = svc.buildScenario(planId, ScenarioType.PRUDENT, 0.0, 2.0, "n/a");
        assertEquals(0.0, zero.getEstimatedKg());
        assertEquals(0, zero.getEstimatedWorkers());
        assertEquals(0, zero.getEstimatedDays());

        // 1000 kg/ha * 2 ha = 2000 kg -> workers = ceil(2000/800) = 3, days = ceil(2000/(3*80)) = ceil(8.33) = 9
        HarvestScenario med = svc.buildScenario(planId, ScenarioType.MEDIAN, 1000.0, 2.0, "ok");
        assertEquals(2000.0, med.getEstimatedKg());
        assertEquals(3, med.getEstimatedWorkers());
        assertEquals(9, med.getEstimatedDays());
    }

    @Test
    void handleHarvestValidated_createsGapAlertIdempotentlyAboveThreshold() {
        var forecastRepo = mock(YieldForecastRepository.class);
        var notifRepo = mock(NotificationRepository.class);
        var notifSvc = new NotificationService(notifRepo);
        var svc = new HarvestPlanningService(
                mock(HarvestPlanRepository.class),
                mock(HarvestScenarioRepository.class),
                forecastRepo, notifSvc, RestClient.builder(),
                "http://farm:8081", 800.0, 80.0, 15.0);

        UUID parcelId = UUID.randomUUID();
        UUID harvestId = UUID.randomUUID();
        YieldForecast f = new YieldForecast(UUID.randomUUID(), parcelId, 2026, LocalDate.of(2026, 5, 1),
                6, UUID.randomUUID(), "Morocco", 1300.0, List.of(), ForecastStatus.TERMINE, Instant.now());
        f.setPredictedYieldKgHa(1000.0);

        when(forecastRepo.findTopByParcelIdAndCampaignYearOrderByCreatedAtDesc(parcelId, 2026))
                .thenReturn(Optional.of(f));
        when(notifRepo.existsByIdempotencyKey("gap:" + harvestId)).thenReturn(false, true);

        // Ecart = |1400 - 1000| / 1000 = 40% > 15%
        HarvestValidatedEvent evt = new HarvestValidatedEvent(
                UUID.randomUUID(), Instant.now(), harvestId, parcelId, 2026, LocalDate.of(2026, 11, 15), 2800.0, 1400.0);
        svc.handleHarvestValidated(evt);
        svc.handleHarvestValidated(evt); // doublon
        verify(notifRepo, times(1)).save(any(Notification.class));
    }

    @Test
    void notificationMarkAsRead_enforcesParcelIsolation() {
        var notifRepo = mock(NotificationRepository.class);
        var notifSvc = new NotificationService(notifRepo);
        UUID otherParcel = UUID.randomUUID();
        UUID notifId = UUID.randomUUID();
        Notification n = new Notification(notifId, null, otherParcel, "PLAN_GAP_DETECTED",
                "t", "m", false, "gap:1", Instant.now());
        when(notifRepo.findById(notifId)).thenReturn(Optional.of(n));

        AuthPrincipal farmer = new AuthPrincipal(UUID.randomUUID(), "f1", "AGRICULTEUR",
                List.of(UUID.randomUUID().toString()), "tok");
        ApiException ex = assertThrows(ApiException.class, () -> notifSvc.markAsRead(notifId, farmer));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());

        AuthPrincipal agro = new AuthPrincipal(UUID.randomUUID(), "a1", "AGRONOME", List.of("*"), "tok");
        when(notifRepo.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        assertTrue(notifSvc.markAsRead(notifId, agro).getIsRead());
    }
}
