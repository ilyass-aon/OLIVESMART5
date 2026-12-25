package ma.olivesmart.forecastplanning.web;

import ma.olivesmart.forecastplanning.domain.Notification;
import ma.olivesmart.forecastplanning.security.AuthPrincipal;
import ma.olivesmart.forecastplanning.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<Notification> list(@AuthenticationPrincipal AuthPrincipal principal) {
        return notificationService.list(principal);
    }

    @PatchMapping("/{id}/read")
    public Notification markRead(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        return notificationService.markAsRead(id, principal);
    }
}
