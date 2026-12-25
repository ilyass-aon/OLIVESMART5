package ma.olivesmart.datafeature.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import ma.olivesmart.datafeature.domain.FeatureSet;
import ma.olivesmart.datafeature.security.AuthPrincipal;
import ma.olivesmart.datafeature.service.FeatureEngineeringService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/feature-sets")
public class FeatureSetController {
    private final FeatureEngineeringService featureService;

    public FeatureSetController(FeatureEngineeringService featureService) {
        this.featureService = featureService;
    }

    @PostMapping
    public ResponseEntity<FeatureSetResponse> create(@Valid @RequestBody CreateFeatureSetRequest req,
                                                     @AuthenticationPrincipal AuthPrincipal principal) {
        FeatureSet fs = featureService.buildFeatureSet(
                req.parcelId(), req.campaignYear(), req.horizonMonths(), req.country(), principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(fs));
    }

    @GetMapping("/{id}")
    public FeatureSetResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        return toResponse(featureService.getFeatureSet(id, principal));
    }

    private FeatureSetResponse toResponse(FeatureSet fs) {
        return new FeatureSetResponse(
                fs.getId(),
                fs.getParcelId(),
                fs.getCampaignYear(),
                fs.getForecastDate(),
                fs.getHorizonMonths(),
                "NATIONALE",
                FeatureEngineeringService.DISCLAIMER,
                fs.getFeaturesJson(),
                fs.getCreatedAt()
        );
    }

    public record CreateFeatureSetRequest(
            @NotNull UUID parcelId,
            @NotNull Integer campaignYear,
            @NotNull Integer horizonMonths,
            String country
    ) {}

    public record FeatureSetResponse(
            UUID id,
            UUID parcelId,
            Integer campaignYear,
            LocalDate forecastDate,
            Integer horizonMonths,
            String scope,
            String disclaimer,
            Map<String, Object> features,
            Instant createdAt
    ) {}
}
