package ma.olivesmart.datafeature.service;

import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/**
 * Pipeline d'ingestion et d'agregation anti-fuite pour dataset_10pays.csv.
 * - Ne modifie jamais le CSV brut.
 * - Realigne le Maroc sur recolte == annee_fao (correction non confirmee par FAOSTAT QCL).
 * - Recalcule y1 et y2 strictement par pays.
 * - Exclut NDVI, jours_froids, jours_30, jours_35 et annee_fao des features.
 * - Exclut les campagnes sans y1 ou y2 reels.
 */
@Component
public class DatasetCsvPipeline {

    public static final List<Integer> HORIZONS = List.of(6, 3, 1);

    public record RawMonthlyRow(
            String pays,
            int recolte,
            int annee,
            int mois,
            double t2m,
            double t2mMax,
            double t2mMin,
            double pluieMm,
            double rh2m,
            double rayonnement,
            double rendement,
            int anneeFao
    ) {
        public LocalDate observationDate() {
            return LocalDate.of(annee, mois, 1);
        }
    }

    public record TrainingRecord(
            String pays,
            int campaignYear,
            int horizonMonths,
            LocalDate forecastDate,
            double yieldKgHa,
            Map<String, Object> features
    ) {}

    public record PipelineResult(
            int rawRowsCount,
            int alignedCampaignsCount,
            int validCampaignsCount,
            List<TrainingRecord> trainingRecords
    ) {}

    public static LocalDate forecastDateFor(int campaignYear, int horizonMonths) {
        return switch (horizonMonths) {
            case 6 -> LocalDate.of(campaignYear, 5, 1);
            case 3 -> LocalDate.of(campaignYear, 8, 1);
            case 1 -> LocalDate.of(campaignYear, 10, 1);
            default -> throw new IllegalArgumentException("horizonMonths doit etre 1, 3 ou 6");
        };
    }

    public PipelineResult process(InputStream inputStream) throws IOException {
        List<RawMonthlyRow> rawRows = parseCsv(inputStream);

        // 1. Regrouper les lignes climatiques par (pays, recolte)
        Map<String, List<RawMonthlyRow>> climateByCountryYear = new HashMap<>();
        // 2. Regrouper les rendements nationaux FAOSTAT par (pays, annee_fao)
        Map<String, Double> faoYieldByCountryYear = new HashMap<>();

        for (RawMonthlyRow row : rawRows) {
            climateByCountryYear
                    .computeIfAbsent(key(row.pays(), row.recolte()), k -> new ArrayList<>())
                    .add(row);
            faoYieldByCountryYear.putIfAbsent(key(row.pays(), row.anneeFao()), row.rendement());
        }

        // 3. Realignement strict : fenetre climatique nov(Y-1)->oct(Y) associee au rendement annee_fao = Y
        Map<String, TreeMap<Integer, Double>> yieldsByCountry = new TreeMap<>();
        Map<String, List<RawMonthlyRow>> alignedClimate = new HashMap<>();
        int alignedCount = 0;

        for (Map.Entry<String, List<RawMonthlyRow>> entry : climateByCountryYear.entrySet()) {
            String k = entry.getKey();
            Double faoYield = faoYieldByCountryYear.get(k);
            if (faoYield == null || faoYield <= 0) {
                continue;
            }
            RawMonthlyRow sample = entry.getValue().get(0);
            yieldsByCountry
                    .computeIfAbsent(sample.pays(), c -> new TreeMap<>())
                    .put(sample.recolte(), faoYield);
            alignedClimate.put(k, entry.getValue());
            alignedCount++;
        }

        // 4. Recalcul strict de y1 et y2 par pays + exclusion des campagnes sans lags reels
        List<TrainingRecord> trainingRecords = new ArrayList<>();
        int validCampaigns = 0;

        for (Map.Entry<String, TreeMap<Integer, Double>> countryEntry : yieldsByCountry.entrySet()) {
            String pays = countryEntry.getKey();
            TreeMap<Integer, Double> yearYields = countryEntry.getValue();

            for (Map.Entry<Integer, Double> yearEntry : yearYields.entrySet()) {
                int campaignYear = yearEntry.getKey();
                double targetYield = yearEntry.getValue();
                Double y1 = yearYields.get(campaignYear - 1);
                Double y2 = yearYields.get(campaignYear - 2);
                if (y1 == null || y2 == null) {
                    continue;
                }
                validCampaigns++;

                List<RawMonthlyRow> rows = alignedClimate.get(key(pays, campaignYear));
                LocalDate seasonStart = LocalDate.of(campaignYear - 1, 11, 1);

                for (int horizon : HORIZONS) {
                    LocalDate forecastDate = forecastDateFor(campaignYear, horizon);
                    List<RawMonthlyRow> window = rows.stream()
                            .filter(r -> {
                                LocalDate d = r.observationDate();
                                return !d.isBefore(seasonStart) && d.isBefore(forecastDate);
                            })
                            .toList();
                    if (window.isEmpty()) {
                        continue;
                    }

                    double t2mMean = window.stream().mapToDouble(RawMonthlyRow::t2m).average().orElse(0.0);
                    double t2mMaxMean = window.stream().mapToDouble(RawMonthlyRow::t2mMax).average().orElse(0.0);
                    double t2mMinMean = window.stream().mapToDouble(RawMonthlyRow::t2mMin).average().orElse(0.0);
                    double pluieTotal = window.stream().mapToDouble(RawMonthlyRow::pluieMm).sum();
                    double rh2mMean = window.stream().mapToDouble(RawMonthlyRow::rh2m).average().orElse(0.0);
                    double rayMean = window.stream().mapToDouble(RawMonthlyRow::rayonnement).average().orElse(0.0);

                    Map<String, Object> features = new LinkedHashMap<>();
                    features.put("pays", pays);
                    features.put("horizon_months", horizon);
                    features.put("months_count", window.size());
                    features.put("t2m_mean", round(t2mMean));
                    features.put("t2m_max_mean", round(t2mMaxMean));
                    features.put("t2m_min_mean", round(t2mMinMean));
                    features.put("pluie_total_mm", round(pluieTotal));
                    features.put("rh2m_mean", round(rh2mMean));
                    features.put("rayonnement_mean", round(rayMean));
                    features.put("y1_kg_ha", y1);
                    features.put("y2_kg_ha", y2);

                    trainingRecords.add(new TrainingRecord(pays, campaignYear, horizon, forecastDate, targetYield, features));
                }
            }
        }

        return new PipelineResult(rawRows.size(), alignedCount, validCampaigns, trainingRecords);
    }

    private List<RawMonthlyRow> parseCsv(InputStream inputStream) throws IOException {
        List<RawMonthlyRow> result = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                throw new IllegalArgumentException("Le fichier CSV est vide");
            }
            String[] headers = headerLine.replace("\uFEFF", "").split(",", -1);
            Map<String, Integer> idx = new HashMap<>();
            for (int i = 0; i < headers.length; i++) {
                idx.put(headers[i].trim(), i);
            }
            String[] required = {"pays", "recolte", "annee", "mois", "T2M", "T2M_MAX", "T2M_MIN",
                    "pluie_mm", "RH2M", "rayonnement", "rendement", "annee_fao"};
            for (String col : required) {
                if (!idx.containsKey(col)) {
                    throw new IllegalArgumentException("Colonne CSV manquante: " + col);
                }
            }

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] parts = line.split(",", -1);
                result.add(new RawMonthlyRow(
                        parts[idx.get("pays")].trim(),
                        Integer.parseInt(parts[idx.get("recolte")].trim()),
                        Integer.parseInt(parts[idx.get("annee")].trim()),
                        Integer.parseInt(parts[idx.get("mois")].trim()),
                        Double.parseDouble(parts[idx.get("T2M")].trim()),
                        Double.parseDouble(parts[idx.get("T2M_MAX")].trim()),
                        Double.parseDouble(parts[idx.get("T2M_MIN")].trim()),
                        Double.parseDouble(parts[idx.get("pluie_mm")].trim()),
                        Double.parseDouble(parts[idx.get("RH2M")].trim()),
                        Double.parseDouble(parts[idx.get("rayonnement")].trim()),
                        Double.parseDouble(parts[idx.get("rendement")].trim()),
                        Integer.parseInt(parts[idx.get("annee_fao")].trim())
                ));
            }
        }
        return result;
    }

    private static String key(String pays, int year) {
        return pays + "|" + year;
    }

    private static double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
