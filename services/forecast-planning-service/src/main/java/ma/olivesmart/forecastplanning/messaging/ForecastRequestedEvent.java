package ma.olivesmart.forecastplanning.messaging;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record ForecastRequestedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID forecastId,
        UUID parcelId,
        Integer campaignYear,
        Integer horizonMonths,
        Map<String, Object> features
) {}
