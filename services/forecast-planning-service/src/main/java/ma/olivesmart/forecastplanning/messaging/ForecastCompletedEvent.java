package ma.olivesmart.forecastplanning.messaging;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record ForecastCompletedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID forecastId,
        UUID parcelId,
        String status,
        Double predictedYieldKgHa,
        Double lowerBound90,
        Double upperBound90,
        Map<String, Object> shapValues,
        String modelVersion,
        String errorMessage
) {}
