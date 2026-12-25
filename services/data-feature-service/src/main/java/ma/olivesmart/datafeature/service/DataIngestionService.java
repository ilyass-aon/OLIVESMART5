package ma.olivesmart.datafeature.service;

import ma.olivesmart.datafeature.domain.*;
import ma.olivesmart.datafeature.repository.*;
import ma.olivesmart.datafeature.web.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class DataIngestionService {
    private final DatasetCsvPipeline csvPipeline;
    private final CsvTrainingRowRepository csvRowRepository;
    private final DataIngestionJobRepository jobRepository;
    private final ClimateObservationRepository climateRepository;
    private final FaostatReferenceRepository faostatRepository;
    private final ParcelReplicaRepository parcelReplicaRepository;
    private final NasaPowerClient nasaPowerClient;
    private final FaostatClient faostatClient;
    private final String defaultCsvPath;

    public DataIngestionService(DatasetCsvPipeline csvPipeline,
                                CsvTrainingRowRepository csvRowRepository,
                                DataIngestionJobRepository jobRepository,
                                ClimateObservationRepository climateRepository,
                                FaostatReferenceRepository faostatRepository,
                                ParcelReplicaRepository parcelReplicaRepository,
                                NasaPowerClient nasaPowerClient,
                                FaostatClient faostatClient,
                                @Value("${app.csv.default-path}") String defaultCsvPath) {
        this.csvPipeline = csvPipeline;
        this.csvRowRepository = csvRowRepository;
        this.jobRepository = jobRepository;
        this.climateRepository = climateRepository;
        this.faostatRepository = faostatRepository;
        this.parcelReplicaRepository = parcelReplicaRepository;
        this.nasaPowerClient = nasaPowerClient;
        this.faostatClient = faostatClient;
        this.defaultCsvPath = defaultCsvPath;
    }

    @Transactional
    public ImportSummary importCsv(InputStream inputStream, String sourceFileName) {
        DataIngestionJob job = jobRepository.save(new DataIngestionJob(
                UUID.randomUUID(), SourceType.CSV, JobStatus.EN_COURS, 0, Instant.now()));
        try {
            InputStream stream = inputStream != null ? inputStream : Files.newInputStream(Path.of(defaultCsvPath));
            String fileName = sourceFileName != null ? sourceFileName : Path.of(defaultCsvPath).getFileName().toString();

            DatasetCsvPipeline.PipelineResult result = csvPipeline.process(stream);
            csvRowRepository.deleteBySourceFile(fileName);

            Instant now = Instant.now();
            List<CsvTrainingRow> entities = result.trainingRecords().stream()
                    .map(r -> new CsvTrainingRow(
                            UUID.randomUUID(), fileName, r.pays(), r.campaignYear(),
                            r.features(), r.yieldKgHa(), now
                    ))
                    .toList();
            csvRowRepository.saveAll(entities);

            // Alimenter aussi faostat_references avec les rendements nationaux du CSV
            Set<String> seenFao = new HashSet<>();
            for (DatasetCsvPipeline.TrainingRecord r : result.trainingRecords()) {
                String k = r.pays() + "|" + r.campaignYear();
                if (seenFao.add(k)) {
                    upsertFao(r.pays(), r.campaignYear(), r.yieldKgHa());
                }
            }

            job.setStatus(JobStatus.TERMINE);
            job.setRecordsCount(entities.size());
            job.setFinishedAt(Instant.now());
            jobRepository.save(job);

            return new ImportSummary(
                    job.getId(), fileName, result.rawRowsCount(),
                    result.alignedCampaignsCount(), result.validCampaignsCount(),
                    entities.size(),
                    "Correction Maroc appliquee (recolte == annee_fao, non confirmee par API FAOSTAT QCL)."
            );
        } catch (IOException | RuntimeException ex) {
            job.setStatus(JobStatus.ECHEC);
            job.setErrorMessage(ex.getMessage());
            job.setFinishedAt(Instant.now());
            jobRepository.save(job);
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "IMPORT_CSV_ECHOUE", ex.getMessage());
        }
    }

    @Transactional
    public DataIngestionJob syncNasaPower(UUID parcelId, LocalDate startDate, LocalDate endDate) {
        ParcelReplica replica = parcelReplicaRepository.findById(parcelId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PARCELLE_INCONNUE",
                        "Parcelle absente de parcel_replicas: " + parcelId));
        DataIngestionJob job = jobRepository.save(new DataIngestionJob(
                UUID.randomUUID(), SourceType.NASA_POWER, JobStatus.EN_COURS, 0, Instant.now()));
        try {
            List<ClimateObservation> observations = nasaPowerClient.fetchMonthly(
                    parcelId, replica.getCentroidLat(), replica.getCentroidLon(), startDate, endDate);
            int saved = 0;
            for (ClimateObservation obs : observations) {
                if (climateRepository.findByParcelIdAndObservationDateAndSource(
                        obs.getParcelId(), obs.getObservationDate(), obs.getSource()).isEmpty()) {
                    climateRepository.save(obs);
                    saved++;
                }
            }
            job.setStatus(JobStatus.TERMINE);
            job.setRecordsCount(saved);
            job.setFinishedAt(Instant.now());
            return jobRepository.save(job);
        } catch (RuntimeException ex) {
            job.setStatus(JobStatus.ECHEC);
            job.setErrorMessage(ex.getMessage());
            job.setFinishedAt(Instant.now());
            jobRepository.save(job);
            throw ex;
        }
    }

    @Transactional
    public DataIngestionJob syncFaostat(String countryCode, int startYear, int endYear) {
        DataIngestionJob job = jobRepository.save(new DataIngestionJob(
                UUID.randomUUID(), SourceType.FAOSTAT, JobStatus.EN_COURS, 0, Instant.now()));
        try {
            List<FaostatReference> refs = faostatClient.fetchOliveYields(countryCode, startYear, endYear);
            for (FaostatReference ref : refs) {
                upsertFao(ref.getCountryCode(), ref.getYear(), ref.getYieldKgHa());
            }
            job.setStatus(JobStatus.TERMINE);
            job.setRecordsCount(refs.size());
            job.setFinishedAt(Instant.now());
            return jobRepository.save(job);
        } catch (RuntimeException ex) {
            job.setStatus(JobStatus.ECHEC);
            job.setErrorMessage(ex.getMessage());
            job.setFinishedAt(Instant.now());
            jobRepository.save(job);
            throw ex;
        }
    }

    public List<Map<String, Object>> getTrainingDataset(Integer horizonMonths) {
        return csvRowRepository.findAll().stream()
                .filter(row -> horizonMonths == null
                        || Objects.equals(String.valueOf(row.getFeaturesJson().get("horizon_months")), String.valueOf(horizonMonths)))
                .map(row -> {
                    Map<String, Object> m = new LinkedHashMap<>(row.getFeaturesJson());
                    m.put("campaign_year", row.getCampaignYear());
                    m.put("yield_kg_ha", row.getYieldKgHa());
                    return m;
                })
                .toList();
    }

    public List<DataIngestionJob> listJobs() {
        return jobRepository.findAll();
    }

    private void upsertFao(String countryCode, int year, double yieldKgHa) {
        var existing = faostatRepository.findByCountryCodeAndYearAndItem(countryCode, year, "Olives");
        if (existing.isPresent()) {
            FaostatReference ref = existing.get();
            ref.setYieldKgHa(yieldKgHa);
            faostatRepository.save(ref);
        } else {
            faostatRepository.save(new FaostatReference(UUID.randomUUID(), countryCode, year, "Olives", yieldKgHa, null));
        }
    }

    public record ImportSummary(
            UUID jobId,
            String sourceFile,
            int rawRowsCount,
            int alignedCampaignsCount,
            int validCampaignsCount,
            int trainingRowsStored,
            String note
    ) {}
}
