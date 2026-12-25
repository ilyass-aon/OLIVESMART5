package ma.olivesmart.forecastplanning.service;

import ma.olivesmart.forecastplanning.domain.Notification;
import ma.olivesmart.forecastplanning.repository.NotificationRepository;
import ma.olivesmart.forecastplanning.security.AuthPrincipal;
import ma.olivesmart.forecastplanning.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {
    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void createIdempotent(UUID userId, UUID parcelId, String eventType, String title,
                                 String message, String idempotencyKey) {
        if (notificationRepository.existsByIdempotencyKey(idempotencyKey)) {
            return;
        }
        notificationRepository.save(new Notification(
                UUID.randomUUID(), userId, parcelId, eventType, title, message, false, idempotencyKey, Instant.now()
        ));
    }

    public List<Notification> list(AuthPrincipal principal) {
        if ("AGRONOME".equals(principal.role()) || "ADMIN".equals(principal.role())) {
            return notificationRepository.findAllByOrderByCreatedAtDesc();
        }
        List<UUID> allowed = principal.allowedParcelUuids();
        return allowed.isEmpty() ? List.of() : notificationRepository.findByParcelIdInOrderByCreatedAtDesc(allowed);
    }

    @Transactional
    public Notification markAsRead(UUID notificationId, AuthPrincipal principal) {
        Notification notif = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOTIFICATION_INTROUVABLE",
                        "Notification introuvable: " + notificationId));
        if (!"AGRONOME".equals(principal.role()) && !"ADMIN".equals(principal.role())) {
            if (!principal.canAccessParcel(notif.getParcelId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
                        "Vous n'avez pas acces a la notification " + notificationId);
            }
        }
        notif.setIsRead(true);
        return notificationRepository.save(notif);
    }
}
