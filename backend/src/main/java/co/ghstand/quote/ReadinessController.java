package co.ghstand.quote;

import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ReadinessController {
  private final ApplicationAvailability availability;
  ReadinessController(ApplicationAvailability availability) { this.availability = availability; }
  @GetMapping("/health")
  ResponseEntity<Void> health() {
    return ResponseEntity.status(availability.getReadinessState() == ReadinessState.ACCEPTING_TRAFFIC ? 200 : 503).build();
  }
}
