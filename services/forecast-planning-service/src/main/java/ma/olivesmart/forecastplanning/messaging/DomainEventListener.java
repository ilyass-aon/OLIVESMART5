package ma.olivesmart.forecastplanning.messaging;

import ma.olivesmart.forecastplanning.service.ForecastOrchestrationService;
import ma.olivesmart.forecastplanning.service.HarvestPlanningService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class DomainEventListener {
    private final ForecastOrchestrationService forecastService;
    private final HarvestPlanningService planningService;

    public DomainEventListener(ForecastOrchestrationService forecastService,
                               HarvestPlanningService planningService) {
        this.forecastService = forecastService;
        this.planningService = planningService;
    }

    @RabbitListener(queues = "forecast-planning.forecast-completed")
    public void onForecastCompleted(ForecastCompletedEvent event) {
        forecastService.handleForecastCompleted(event);
    }

    @RabbitListener(queues = "forecast-planning.harvest-validated")
    public void onHarvestValidated(HarvestValidatedEvent event) {
        planningService.handleHarvestValidated(event);
    }
}
