package ma.olivesmart.farmharvest.service;

import ma.olivesmart.farmharvest.domain.HarvestRecord;
import ma.olivesmart.farmharvest.domain.Parcel;
import ma.olivesmart.farmharvest.domain.PlausibilityStatus;
import ma.olivesmart.farmharvest.domain.ValidationStatus;
import ma.olivesmart.farmharvest.messaging.DomainEventPublisher;
import ma.olivesmart.farmharvest.messaging.HarvestValidatedEvent;
import ma.olivesmart.farmharvest.repository.HarvestRecordRepository;
import ma.olivesmart.farmharvest.repository.ParcelRepository;
import ma.olivesmart.farmharvest.security.AuthPrincipal;
import ma.olivesmart.farmharvest.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class HarvestService {
    private final HarvestRecordRepository harvestRepository;
    private final ParcelRepository parcelRepository;
    private final PlausibilityService plausibilityService;
    private final DomainEventPublisher eventPublisher;

    public HarvestService(HarvestRecordRepository harvestRepository,
                          ParcelRepository parcelRepository,
                          PlausibilityService plausibilityService,
                          DomainEventPublisher eventPublisher) {
        this.harvestRepository = harvestRepository;
        this.parcelRepository = parcelRepository;
        this.plausibilityService = plausibilityService;
        this.eventPublisher = eventPublisher;
    }

    public List<HarvestRecord> listHarvests(UUID parcelId, AuthPrincipal principal) {
        if (parcelId != null) {
            if (!principal.canAccessParcel(parcelId)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                        "Vous n'avez pas acces a la parcelle " + parcelId);
            }
            return harvestRepository.findByParcelId(parcelId);
        }
        if (principal.canAccessAllParcels()) {
            return harvestRepository.findAll();
        }
        List<UUID> allowed = principal.allowedParcelUuids();
        return allowed.isEmpty() ? List.of() : harvestRepository.findByParcelIdIn(allowed);
    }

    public HarvestRecord getHarvest(UUID harvestId, AuthPrincipal principal) {
        HarvestRecord record = harvestRepository.findById(harvestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RECOLTE_INTROUVABLE",
                        "Recolte introuvable: " + harvestId));
        if (!principal.canAccessParcel(record.getParcelId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                    "Vous n'avez pas acces a la recolte " + harvestId);
        }
        return record;
    }

    @Transactional
    public HarvestRecord declareHarvest(UUID parcelId, Integer campaignYear, LocalDate harvestDate,
                                        Double quantityKg, AuthPrincipal principal) {
        if (!principal.canAccessParcel(parcelId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                    "Vous n'avez pas acces a la parcelle " + parcelId);
        }
        Parcel parcel = parcelRepository.findById(parcelId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PARCELLE_INTROUVABLE",
                        "Parcelle introuvable: " + parcelId));

        double yieldKgHa = quantityKg / parcel.getAreaHa();
        PlausibilityStatus plausibility = plausibilityService.evaluate(yieldKgHa);

        HarvestRecord record = new HarvestRecord(
                UUID.randomUUID(), parcelId, campaignYear, harvestDate,
                quantityKg, yieldKgHa, plausibility, ValidationStatus.EN_ATTENTE, Instant.now()
        );
        return harvestRepository.save(record);
    }

    @Transactional
    public HarvestRecord validateHarvest(UUID harvestId, boolean approved, String comment, AuthPrincipal principal) {
        HarvestRecord record = harvestRepository.findById(harvestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RECOLTE_INTROUVABLE",
                        "Recolte introuvable: " + harvestId));

        if (record.getValidationStatus() != ValidationStatus.EN_ATTENTE) {
            throw new ApiException(HttpStatus.CONFLICT, "RECOLTE_DEJA_TRAITEE",
                    "La recolte a deja ete validee ou rejetee");
        }

        Instant now = Instant.now();
        record.setValidationStatus(approved ? ValidationStatus.VALIDEE : ValidationStatus.REJETEE);
        record.setValidatedBy(principal.userId());
        record.setValidatedAt(now);
        record.setComment(comment);
        HarvestRecord saved = harvestRepository.save(record);

        if (approved) {
            eventPublisher.publishHarvestValidated(new HarvestValidatedEvent(
                    UUID.randomUUID(), now, saved.getId(), saved.getParcelId(),
                    saved.getCampaignYear(), saved.getHarvestDate(),
                    saved.getQuantityKg(), saved.getYieldKgHa()
            ));
        }
        return saved;
    }
}
