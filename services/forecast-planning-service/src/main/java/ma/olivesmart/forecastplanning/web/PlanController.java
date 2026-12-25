package ma.olivesmart.forecastplanning.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import ma.olivesmart.forecastplanning.security.AuthPrincipal;
import ma.olivesmart.forecastplanning.service.HarvestPlanningService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/plans")
public class PlanController {
    private final HarvestPlanningService planningService;

    public PlanController(HarvestPlanningService planningService) {
        this.planningService = planningService;
    }

    @PostMapping("/generate")
    public ResponseEntity<HarvestPlanningService.PlanWithScenarios> generate(
            @Valid @RequestBody GeneratePlanRequest req,
            @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(planningService.generatePlan(req.parcelId(), req.campaignYear(), req.forecastId(), principal));
    }

    @GetMapping("/{campaignYear}")
    public List<HarvestPlanningService.PlanWithScenarios> listByCampaign(
            @PathVariable int campaignYear,
            @RequestParam(required = false) UUID parcelId,
            @AuthenticationPrincipal AuthPrincipal principal) {
        return planningService.getPlansByCampaign(campaignYear, parcelId, principal);
    }

    public record GeneratePlanRequest(
            @NotNull UUID parcelId,
            @NotNull Integer campaignYear,
            @NotNull UUID forecastId
    ) {}
}
