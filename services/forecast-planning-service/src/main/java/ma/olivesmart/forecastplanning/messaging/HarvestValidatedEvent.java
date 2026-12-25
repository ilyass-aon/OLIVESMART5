package ma.olivesmart.forecastplanning.messaging;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record HarvestValidatedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID harvestId,
        UUID parcelId,
        Integer campaignYear,
        LocalDate harvestDate,
        Double quantityKg,
        Double yieldKgHa
) {}
