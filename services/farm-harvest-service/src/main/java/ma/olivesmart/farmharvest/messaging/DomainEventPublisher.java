package ma.olivesmart.farmharvest.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class DomainEventPublisher {
    private final RabbitTemplate rabbitTemplate;
    private final String exchange;

    public DomainEventPublisher(RabbitTemplate rabbitTemplate,
                                @Value("${app.rabbitmq.exchange:olive.events}") String exchange) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
    }

    public void publishParcelCreated(ParcelEvent event) {
        rabbitTemplate.convertAndSend(exchange, "parcel.created", event);
    }

    public void publishParcelUpdated(ParcelEvent event) {
        rabbitTemplate.convertAndSend(exchange, "parcel.updated", event);
    }

    public void publishHarvestValidated(HarvestValidatedEvent event) {
        rabbitTemplate.convertAndSend(exchange, "harvest.validated", event);
    }
}
