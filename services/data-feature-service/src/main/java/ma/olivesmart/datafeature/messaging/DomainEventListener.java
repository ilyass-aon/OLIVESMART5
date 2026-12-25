package ma.olivesmart.datafeature.messaging;

import ma.olivesmart.datafeature.domain.ParcelReplica;
import ma.olivesmart.datafeature.domain.ValidatedHarvestHistory;
import ma.olivesmart.datafeature.repository.ParcelReplicaRepository;
import ma.olivesmart.datafeature.repository.ValidatedHarvestHistoryRepository;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class DomainEventListener {
    private final ParcelReplicaRepository parcelReplicaRepository;
    private final ValidatedHarvestHistoryRepository harvestHistoryRepository;

    public DomainEventListener(ParcelReplicaRepository parcelReplicaRepository,
                               ValidatedHarvestHistoryRepository harvestHistoryRepository) {
        this.parcelReplicaRepository = parcelReplicaRepository;
        this.harvestHistoryRepository = harvestHistoryRepository;
    }

    @RabbitListener(queues = "data-feature.parcel-created")
    public void onParcelCreated(ParcelEvent event) {
        upsertParcel(event);
    }

    @RabbitListener(queues = "data-feature.parcel-updated")
    public void onParcelUpdated(ParcelEvent event) {
        upsertParcel(event);
    }

    @RabbitListener(queues = "data-feature.harvest-validated")
    public void onHarvestValidated(HarvestValidatedEvent event) {
        if (!harvestHistoryRepository.existsById(event.harvestId())) {
            harvestHistoryRepository.save(new ValidatedHarvestHistory(
                    event.harvestId(),
                    event.parcelId(),
                    event.campaignYear(),
                    event.harvestDate(),
                    event.yieldKgHa(),
                    Instant.now()
            ));
        }
    }

    private void upsertParcel(ParcelEvent event) {
        parcelReplicaRepository.save(new ParcelReplica(
                event.parcelId(),
                event.name(),
                event.region(),
                event.variety(),
                event.irrigationMode(),
                event.treeCount(),
                event.areaHa(),
                event.centroidLat(),
                event.centroidLon(),
                event.occurredAt() != null ? event.occurredAt() : Instant.now()
        ));
    }
}
