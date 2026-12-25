package ma.olivesmart.forecastplanning.repository;

import ma.olivesmart.forecastplanning.domain.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    boolean existsByIdempotencyKey(String idempotencyKey);
    List<Notification> findByParcelIdInOrderByCreatedAtDesc(List<UUID> parcelIds);
    List<Notification> findAllByOrderByCreatedAtDesc();
}
