package ma.olivesmart.forecastplanning.messaging;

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
    public Queue forecastCompletedQueue(@Value("${app.rabbitmq.dlq-exchange:olive.dlq.exchange}") String dlqExchange) {
        return QueueBuilder.durable("forecast-planning.forecast-completed")
                .withArgument("x-dead-letter-exchange", dlqExchange)
                .withArgument("x-dead-letter-routing-key", "olive.dlq")
                .build();
    }

    @Bean
    public Binding bindForecastCompleted(Queue forecastCompletedQueue, TopicExchange oliveEventsExchange) {
        return BindingBuilder.bind(forecastCompletedQueue).to(oliveEventsExchange).with("forecast.completed");
    }

    @Bean
    public Queue planningHarvestValidatedQueue(@Value("${app.rabbitmq.dlq-exchange:olive.dlq.exchange}") String dlqExchange) {
        return QueueBuilder.durable("forecast-planning.harvest-validated")
                .withArgument("x-dead-letter-exchange", dlqExchange)
                .withArgument("x-dead-letter-routing-key", "olive.dlq")
                .build();
    }

    @Bean
    public Binding bindHarvestValidated(Queue planningHarvestValidatedQueue, TopicExchange oliveEventsExchange) {
        return BindingBuilder.bind(planningHarvestValidatedQueue).to(oliveEventsExchange).with("harvest.validated");
    }

    @Bean
    public MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        ObjectMapper rabbitMapper = objectMapper.copy()
                .findAndRegisterModules()
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return new Jackson2JsonMessageConverter(rabbitMapper);
    }
}
