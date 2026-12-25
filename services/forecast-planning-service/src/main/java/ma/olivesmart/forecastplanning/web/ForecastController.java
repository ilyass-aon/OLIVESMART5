package ma.olivesmart.forecastplanning.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import ma.olivesmart.forecastplanning.domain.ForecastStatus;
import ma.olivesmart.forecastplanning.domain.YieldForecast;
import ma.olivesmart.forecastplanning.security.AuthPrincipal;
import ma.olivesmart.forecastplanning.service.ForecastOrchestrationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/yield-forecasts")
public class ForecastController {
    private final ForecastOrchestrationService forecastService;

    public ForecastController(ForecastOrchestrationService forecastService) {
        this.forecastService = forecastService;
    }

    @PostMapping
    public ResponseEntity<ForecastResponse> create(@Valid @RequestBody CreateForecastRequest req,
                                                   @AuthenticationPrincipal AuthPrincipal principal) {
        YieldForecast f = forecastService.requestForecast(
                req.parcelId(), req.campaignYear(), req.horizonMonths(), req.country(), principal);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(toResponse(f));
    }

    @GetMapping("/{id}")
    public ForecastResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        return toResponse(forecastService.getForecast(id, principal));
    }

    @GetMapping
    public List<ForecastResponse> list(@RequestParam(required = false) UUID parcelId,
                                       @AuthenticationPrincipal AuthPrincipal principal) {
        return forecastService.listForecasts(parcelId, principal).stream().map(this::toResponse).toList();
    }

    private ForecastResponse toResponse(YieldForecast f) {
        return new ForecastResponse(
                f.getId(), f.getParcelId(), f.getCampaignYear(), f.getForecastDate(),
                f.getHorizonMonths(), f.getCountry(), "NATIONALE",
                ForecastOrchestrationService.DISCLAIMER,
                f.getStatus(), f.getPredictedYieldKgHa(), f.getBaselineY1KgHa(),
                f.getLowerBound90(), f.getUpperBound90(),
                f.getShapValuesJson(), f.getWarningsJson(),
                f.getModelVersion(), f.getErrorMessage(), f.getCreatedAt(), f.getCompletedAt()
        );
    }

    public record CreateForecastRequest(
            @NotNull UUID parcelId,
            @NotNull Integer campaignYear,
            @NotNull Integer horizonMonths,
            String country
    ) {}

    public record ForecastResponse(
            UUID id,
            UUID parcelId,
            Integer campaignYear,
            LocalDate forecastDate,
            Integer horizonMonths,
            String country,
            String scope,
            String disclaimer,
            ForecastStatus status,
            Double predictedYieldKgHa,
            Double baselineY1KgHa,
            Double lowerBound90,
            Double upperBound90,
            Map<String, Object> shapValues,
            List<String> warnings,
            String modelVersion,
            String errorMessage,
            Instant createdAt,
            Instant completedAt
    ) {}
}
