package ma.olivesmart.datafeature.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange oliveEventsExchange(@Value("${app.rabbitmq.exchange:olive.events}") String exchange) {
        return ExchangeBuilder.topicExchange(exchange).durable(true).build();
    }

    @Bean
    public DirectExchange dlqExchange(@Value("${app.rabbitmq.dlq-exchange:olive.dlq.exchange}") String exchange) {
        return ExchangeBuilder.directExchange(exchange).durable(true).build();
    }

    @Bean
    public Queue dlqQueue(@Value("${app.rabbitmq.dlq-queue:olive.dlq}") String queue) {
        return QueueBuilder.durable(queue).build();
    }

    @Bean
    public Binding dlqBinding(Queue dlqQueue, DirectExchange dlqExchange) {
        return BindingBuilder.bind(dlqQueue).to(dlqExchange).with("olive.dlq");
    }

    @Bean
    public Queue dataFeatureParcelCreatedQueue(@Value("${app.rabbitmq.dlq-exchange:olive.dlq.exchange}") String dlqExchange) {
        return QueueBuilder.durable("data-feature.parcel-created")
                .withArgument("x-dead-letter-exchange", dlqExchange)
                .withArgument("x-dead-letter-routing-key", "olive.dlq")
                .build();
    }

    @Bean
    public Binding bindParcelCreated(Queue dataFeatureParcelCreatedQueue, TopicExchange oliveEventsExchange) {
        return BindingBuilder.bind(dataFeatureParcelCreatedQueue).to(oliveEventsExchange).with("parcel.created");
    }

    @Bean
    public Queue dataFeatureParcelUpdatedQueue(@Value("${app.rabbitmq.dlq-exchange:olive.dlq.exchange}") String dlqExchange) {
        return QueueBuilder.durable("data-feature.parcel-updated")
                .withArgument("x-dead-letter-exchange", dlqExchange)
                .withArgument("x-dead-letter-routing-key", "olive.dlq")
                .build();
    }

    @Bean
    public Binding bindParcelUpdated(Queue dataFeatureParcelUpdatedQueue, TopicExchange oliveEventsExchange) {
        return BindingBuilder.bind(dataFeatureParcelUpdatedQueue).to(oliveEventsExchange).with("parcel.updated");
    }

    @Bean
    public Queue dataFeatureHarvestValidatedQueue(@Value("${app.rabbitmq.dlq-exchange:olive.dlq.exchange}") String dlqExchange) {
        return QueueBuilder.durable("data-feature.harvest-validated")
                .withArgument("x-dead-letter-exchange", dlqExchange)
                .withArgument("x-dead-letter-routing-key", "olive.dlq")
                .build();
    }

    @Bean
    public Binding bindHarvestValidated(Queue dataFeatureHarvestValidatedQueue, TopicExchange oliveEventsExchange) {
        return BindingBuilder.bind(dataFeatureHarvestValidatedQueue).to(oliveEventsExchange).with("harvest.validated");
    }

    @Bean
    public MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        ObjectMapper rabbitMapper = objectMapper.copy()
                .findAndRegisterModules()
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return new Jackson2JsonMessageConverter(rabbitMapper);
    }
}
