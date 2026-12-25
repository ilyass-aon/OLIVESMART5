package ma.olivesmart.farmharvest.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import ma.olivesmart.farmharvest.domain.IrrigationMode;
import ma.olivesmart.farmharvest.domain.Parcel;
import ma.olivesmart.farmharvest.security.AuthPrincipal;
import ma.olivesmart.farmharvest.service.GeoJsonMapper;
import ma.olivesmart.farmharvest.service.ParcelService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/parcels")
public class ParcelController {
    private final ParcelService parcelService;
    private final GeoJsonMapper geoJsonMapper;

    public ParcelController(ParcelService parcelService, GeoJsonMapper geoJsonMapper) {
        this.parcelService = parcelService;
        this.geoJsonMapper = geoJsonMapper;
    }

    @GetMapping
    public List<ParcelResponse> list(@AuthenticationPrincipal AuthPrincipal principal) {
        return parcelService.listParcels(principal).stream().map(this::toResponse).toList();
    }

    @GetMapping("/{id}")
    public ParcelResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        return toResponse(parcelService.getParcel(id, principal));
    }

    @PostMapping
    public ResponseEntity<ParcelResponse> create(@Valid @RequestBody CreateParcelRequest request) {
        Parcel created = parcelService.createParcel(
                request.farmId(), request.name(), request.variety(), request.irrigationMode(),
                request.treeCount(), request.areaHa(), request.geoJsonPolygon()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created));
    }

    @PutMapping("/{id}")
    public ParcelResponse update(@PathVariable UUID id, @RequestBody UpdateParcelRequest request) {
        Parcel updated = parcelService.updateParcel(
                id, request.name(), request.variety(), request.irrigationMode(),
                request.treeCount(), request.areaHa(), request.geoJsonPolygon()
        );
        return toResponse(updated);
    }

    private ParcelResponse toResponse(Parcel p) {
        return new ParcelResponse(
                p.getId(), p.getFarmId(), p.getName(), p.getVariety(), p.getIrrigationMode(),
                p.getTreeCount(), p.getAreaHa(), geoJsonMapper.toGeoJson(p.getGeometry()),
                p.getCentroidLat(), p.getCentroidLon(), p.getUpdatedAt()
        );
    }

    public record CreateParcelRequest(
            @NotNull UUID farmId,
            @NotBlank String name,
            @NotBlank String variety,
            @NotNull IrrigationMode irrigationMode,
            @NotNull @Positive Integer treeCount,
            @NotNull @Positive Double areaHa,
            @NotNull Map<String, Object> geoJsonPolygon
    ) {}

    public record UpdateParcelRequest(
            String name,
            String variety,
            IrrigationMode irrigationMode,
            @Positive Integer treeCount,
            @Positive Double areaHa,
            Map<String, Object> geoJsonPolygon
    ) {}

    public record ParcelResponse(
            UUID id,
            UUID farmId,
            String name,
            String variety,
            IrrigationMode irrigationMode,
            Integer treeCount,
            Double areaHa,
            Map<String, Object> geoJsonPolygon,
            Double centroidLat,
            Double centroidLon,
            Instant updatedAt
    ) {}
}
