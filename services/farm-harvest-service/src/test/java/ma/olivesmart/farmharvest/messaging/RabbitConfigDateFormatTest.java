package ma.olivesmart.farmharvest.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RabbitConfigDateFormatTest {

    @Test
    void jacksonMessageConverter_serializesDatesAsIso8601Strings() {
        RabbitConfig config = new RabbitConfig();
        ObjectMapper baseMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        MessageConverter converter = config.jacksonMessageConverter(baseMapper);

        HarvestValidatedEvent event = new HarvestValidatedEvent(
                UUID.randomUUID(),
                Instant.parse("2026-11-15T10:30:00Z"),
                UUID.randomUUID(),
                UUID.randomUUID(),
                2026,
                LocalDate.of(2026, 11, 15),
                14000.0,
                4000.0
        );

        Message message = converter.toMessage(event, new MessageProperties());
        String json = new String(message.getBody(), StandardCharsets.UTF_8);

        assertTrue(json.contains("\"occurredAt\":\"2026-11-15T10:30:00Z\""), "occurredAt must be ISO-8601 string, got: " + json);
        assertTrue(json.contains("\"harvestDate\":\"2026-11-15\""), "harvestDate must be ISO-8601 string, got: " + json);
        assertFalse(json.contains("[2026,11,15]"), "harvestDate must not be serialized as array");
    }
}
