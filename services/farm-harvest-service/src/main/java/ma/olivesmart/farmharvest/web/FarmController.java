package ma.olivesmart.farmharvest.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import ma.olivesmart.farmharvest.domain.Farm;
import ma.olivesmart.farmharvest.security.AuthPrincipal;
import ma.olivesmart.farmharvest.service.FarmService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/farms")
public class FarmController {
    private final FarmService farmService;

    public FarmController(FarmService farmService) {
        this.farmService = farmService;
    }

    @GetMapping
    public List<Farm> list(@AuthenticationPrincipal AuthPrincipal principal) {
        return farmService.listFarms(principal);
    }

    @PostMapping
    public ResponseEntity<Farm> create(@Valid @RequestBody CreateFarmRequest request,
                                       @AuthenticationPrincipal AuthPrincipal principal) {
        UUID ownerId = request.ownerId() != null ? request.ownerId() : principal.userId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(farmService.createFarm(request.name(), request.region(), ownerId));
    }

    public record CreateFarmRequest(@NotBlank String name, @NotBlank String region, UUID ownerId) {}
}
