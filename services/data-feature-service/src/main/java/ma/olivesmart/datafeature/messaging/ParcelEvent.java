package ma.olivesmart.datafeature.messaging;

import java.time.Instant;
import java.util.UUID;

public record ParcelEvent(
        UUID eventId,
        Instant occurredAt,
        UUID parcelId,
        String name,
        String region,
        String variety,
        String irrigationMode,
        Integer treeCount,
        Double areaHa,
        Double centroidLat,
        Double centroidLon
) {}
