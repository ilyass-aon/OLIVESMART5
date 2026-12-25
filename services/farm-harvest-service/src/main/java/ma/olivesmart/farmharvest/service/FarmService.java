package ma.olivesmart.farmharvest.service;

import ma.olivesmart.farmharvest.domain.Farm;
import ma.olivesmart.farmharvest.domain.Parcel;
import ma.olivesmart.farmharvest.repository.FarmRepository;
import ma.olivesmart.farmharvest.repository.ParcelRepository;
import ma.olivesmart.farmharvest.security.AuthPrincipal;
import ma.olivesmart.farmharvest.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class FarmService {
    private final FarmRepository farmRepository;
    private final ParcelRepository parcelRepository;

    public FarmService(FarmRepository farmRepository, ParcelRepository parcelRepository) {
        this.farmRepository = farmRepository;
        this.parcelRepository = parcelRepository;
    }

    public List<Farm> listFarms(AuthPrincipal principal) {
        if (principal.canAccessAllParcels()) {
            return farmRepository.findAll();
        }
        List<UUID> allowedParcels = principal.allowedParcelUuids();
        if (allowedParcels.isEmpty()) {
            return List.of();
        }
        List<UUID> farmIds = parcelRepository.findByIdIn(allowedParcels).stream()
                .map(Parcel::getFarmId)
                .distinct()
                .toList();
        return farmIds.isEmpty() ? List.of() : farmRepository.findByIdIn(farmIds);
    }

    public Farm createFarm(String name, String region, UUID ownerId) {
        return farmRepository.save(new Farm(UUID.randomUUID(), name, region, ownerId, Instant.now()));
    }

    public Farm getFarmOrThrow(UUID farmId) {
        return farmRepository.findById(farmId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "EXPLOITATION_INTROUVABLE",
                        "Exploitation introuvable: " + farmId));
    }
}
