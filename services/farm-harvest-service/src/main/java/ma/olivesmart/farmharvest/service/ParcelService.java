package ma.olivesmart.farmharvest.service;

import ma.olivesmart.farmharvest.domain.Farm;
import ma.olivesmart.farmharvest.domain.IrrigationMode;
import ma.olivesmart.farmharvest.domain.Parcel;
import ma.olivesmart.farmharvest.messaging.DomainEventPublisher;
import ma.olivesmart.farmharvest.messaging.ParcelEvent;
import ma.olivesmart.farmharvest.repository.ParcelRepository;
import ma.olivesmart.farmharvest.security.AuthPrincipal;
import ma.olivesmart.farmharvest.web.ApiException;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ParcelService {
    private final ParcelRepository parcelRepository;
    private final FarmService farmService;
    private final GeoJsonMapper geoJsonMapper;
    private final DomainEventPublisher eventPublisher;

    public ParcelService(ParcelRepository parcelRepository,
                         FarmService farmService,
                         GeoJsonMapper geoJsonMapper,
                         DomainEventPublisher eventPublisher) {
        this.parcelRepository = parcelRepository;
        this.farmService = farmService;
        this.geoJsonMapper = geoJsonMapper;
        this.eventPublisher = eventPublisher;
    }

    public List<Parcel> listParcels(AuthPrincipal principal) {
        if (principal.canAccessAllParcels()) {
            return parcelRepository.findAll();
        }
        List<UUID> allowed = principal.allowedParcelUuids();
        return allowed.isEmpty() ? List.of() : parcelRepository.findByIdIn(allowed);
    }

    public Parcel getParcel(UUID parcelId, AuthPrincipal principal) {
        if (!principal.canAccessParcel(parcelId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                    "Vous n'avez pas acces a la parcelle " + parcelId);
        }
        return parcelRepository.findById(parcelId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PARCELLE_INTROUVABLE",
                        "Parcelle introuvable: " + parcelId));
    }

    @Transactional
    public Parcel createParcel(UUID farmId, String name, String variety, IrrigationMode irrigationMode,
                               Integer treeCount, Double areaHa, Map<String, Object> geoJsonPolygon) {
        Farm farm = farmService.getFarmOrThrow(farmId);
        Polygon polygon = geoJsonMapper.toPolygon(geoJsonPolygon);
        Point centroid = polygon.getCentroid();
        Instant now = Instant.now();

        Parcel parcel = parcelRepository.save(new Parcel(
                UUID.randomUUID(), farm.getId(), name, variety, irrigationMode,
                treeCount, areaHa, polygon, centroid.getY(), centroid.getX(), now
        ));

        eventPublisher.publishParcelCreated(new ParcelEvent(
                UUID.randomUUID(), now, parcel.getId(), parcel.getName(),
                farm.getRegion(), parcel.getVariety(), parcel.getIrrigationMode().name(),
                parcel.getTreeCount(), parcel.getAreaHa(),
                parcel.getCentroidLat(), parcel.getCentroidLon()
        ));
        return parcel;
    }

    @Transactional
    public Parcel updateParcel(UUID parcelId, String name, String variety, IrrigationMode irrigationMode,
                               Integer treeCount, Double areaHa, Map<String, Object> geoJsonPolygon) {
        Parcel parcel = parcelRepository.findById(parcelId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PARCELLE_INTROUVABLE",
                        "Parcelle introuvable: " + parcelId));
        Farm farm = farmService.getFarmOrThrow(parcel.getFarmId());

        if (name != null) parcel.setName(name);
        if (variety != null) parcel.setVariety(variety);
        if (irrigationMode != null) parcel.setIrrigationMode(irrigationMode);
        if (treeCount != null) parcel.setTreeCount(treeCount);
        if (areaHa != null) parcel.setAreaHa(areaHa);
        if (geoJsonPolygon != null) {
            Polygon polygon = geoJsonMapper.toPolygon(geoJsonPolygon);
            Point centroid = polygon.getCentroid();
            parcel.setGeometry(polygon);
            parcel.setCentroidLat(centroid.getY());
            parcel.setCentroidLon(centroid.getX());
        }
        Instant now = Instant.now();
        parcel.setUpdatedAt(now);
        Parcel saved = parcelRepository.save(parcel);

        eventPublisher.publishParcelUpdated(new ParcelEvent(
                UUID.randomUUID(), now, saved.getId(), saved.getName(),
                farm.getRegion(), saved.getVariety(), saved.getIrrigationMode().name(),
                saved.getTreeCount(), saved.getAreaHa(),
                saved.getCentroidLat(), saved.getCentroidLon()
        ));
        return saved;
    }
}
