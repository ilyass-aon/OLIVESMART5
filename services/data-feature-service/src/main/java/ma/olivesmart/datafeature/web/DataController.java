package ma.olivesmart.datafeature.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ma.olivesmart.datafeature.domain.DataIngestionJob;
import ma.olivesmart.datafeature.service.DataIngestionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/data")
public class DataController {
    private final DataIngestionService ingestionService;

    public DataController(DataIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/import-csv")
    public ResponseEntity<DataIngestionService.ImportSummary> importCsv(
            @RequestParam(value = "file", required = false) MultipartFile file) throws IOException {
        if (file != null && !file.isEmpty()) {
            return ResponseEntity.ok(ingestionService.importCsv(file.getInputStream(), file.getOriginalFilename()));
        }
        return ResponseEntity.ok(ingestionService.importCsv(null, null));
    }

    @PostMapping("/sync/nasa-power")
    public ResponseEntity<DataIngestionJob> syncNasaPower(@Valid @RequestBody NasaSyncRequest req) {
        return ResponseEntity.ok(ingestionService.syncNasaPower(req.parcelId(), req.startDate(), req.endDate()));
    }

    @PostMapping("/sync/faostat")
    public ResponseEntity<DataIngestionJob> syncFaostat(@Valid @RequestBody FaostatSyncRequest req) {
        return ResponseEntity.ok(ingestionService.syncFaostat(req.countryCode(), req.startYear(), req.endYear()));
    }

    @GetMapping("/jobs")
    public List<DataIngestionJob> jobs() {
        return ingestionService.listJobs();
    }

    @GetMapping("/training-dataset")
    public List<Map<String, Object>> trainingDataset(
            @RequestParam(value = "horizonMonths", required = false) Integer horizonMonths) {
        return ingestionService.getTrainingDataset(horizonMonths);
    }

    public record NasaSyncRequest(@NotNull UUID parcelId, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {}
    public record FaostatSyncRequest(@NotBlank String countryCode, @NotNull Integer startYear, @NotNull Integer endYear) {}
}
