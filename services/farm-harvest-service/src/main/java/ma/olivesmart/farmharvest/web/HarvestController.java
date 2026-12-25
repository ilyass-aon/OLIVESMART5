package ma.olivesmart.farmharvest.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import ma.olivesmart.farmharvest.domain.HarvestRecord;
import ma.olivesmart.farmharvest.security.AuthPrincipal;
import ma.olivesmart.farmharvest.service.HarvestService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/harvests")
public class HarvestController {
    private final HarvestService harvestService;

    public HarvestController(HarvestService harvestService) {
        this.harvestService = harvestService;
    }

    @GetMapping
    public List<HarvestRecord> list(@RequestParam(required = false) UUID parcelId,
                                    @AuthenticationPrincipal AuthPrincipal principal) {
        return harvestService.listHarvests(parcelId, principal);
    }

    @GetMapping("/{id}")
    public HarvestRecord get(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        return harvestService.getHarvest(id, principal);
    }

    @PostMapping
    public ResponseEntity<HarvestRecord> declare(@Valid @RequestBody DeclareHarvestRequest request,
                                                 @AuthenticationPrincipal AuthPrincipal principal) {
        HarvestRecord created = harvestService.declareHarvest(
                request.parcelId(), request.campaignYear(), request.harvestDate(), request.quantityKg(), principal
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{id}/validate")
    public HarvestRecord validate(@PathVariable UUID id,
                                  @Valid @RequestBody ValidateHarvestRequest request,
                                  @AuthenticationPrincipal AuthPrincipal principal) {
        return harvestService.validateHarvest(id, request.approved(), request.comment(), principal);
    }

    public record DeclareHarvestRequest(
            @NotNull UUID parcelId,
            @NotNull Integer campaignYear,
            @NotNull LocalDate harvestDate,
            @NotNull @PositiveOrZero Double quantityKg
    ) {}

    public record ValidateHarvestRequest(
            @NotNull Boolean approved,
            String comment
    ) {}
}
