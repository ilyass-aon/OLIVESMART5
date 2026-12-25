package ma.olivesmart.datafeature.service;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class DatasetCsvPipelineTest {

    private final DatasetCsvPipeline pipeline = new DatasetCsvPipeline();

    @Test
    void process_realDataset10Pays_realignsMoroccoAndPreventsLeakage() throws Exception {
        Path csvPath = Path.of("../../data/raw/dataset_10pays.csv");
        assertTrue(Files.exists(csvPath), "dataset_10pays.csv doit exister dans data/raw/");

        DatasetCsvPipeline.PipelineResult result;
        try (InputStream is = Files.newInputStream(csvPath)) {
            result = pipeline.process(is);
        }

        assertEquals(3960, result.rawRowsCount());
        assertEquals(329, result.alignedCampaignsCount());
        assertEquals(309, result.validCampaignsCount());
        assertEquals(927, result.trainingRecords().size()); // 309 * 3 horizons

        // Verifier le realignement Maroc 1995, 1996, 1997 (recolte == annee_fao)
        var ma1995 = findRecord(result, "Morocco", 1995, 1);
        var ma1996 = findRecord(result, "Morocco", 1996, 1);
        var ma1997 = findRecord(result, "Morocco", 1997, 1);

        assertEquals(1051.0, ma1995.yieldKgHa(), 0.01);
        assertEquals(1162.8, (Double) ma1995.features().get("y1_kg_ha"), 0.01);
        assertEquals(1014.6, (Double) ma1995.features().get("y2_kg_ha"), 0.01);

        assertEquals(2168.8, ma1996.yieldKgHa(), 0.01);
        assertEquals(1051.0, (Double) ma1996.features().get("y1_kg_ha"), 0.01);
        assertEquals(1162.8, (Double) ma1996.features().get("y2_kg_ha"), 0.01);

        assertEquals(1213.3, ma1997.yieldKgHa(), 0.01);
        assertEquals(2168.8, (Double) ma1997.features().get("y1_kg_ha"), 0.01);
        assertEquals(1051.0, (Double) ma1997.features().get("y2_kg_ha"), 0.01);

        // Verifier l'exclusion stricte des colonnes interdites
        assertFalse(ma1996.features().containsKey("NDVI"));
        assertFalse(ma1996.features().containsKey("jours_froids"));
        assertFalse(ma1996.features().containsKey("jours_30"));
        assertFalse(ma1996.features().containsKey("jours_35"));
        assertFalse(ma1996.features().containsKey("annee_fao"));

        // Verifier les dates et tailles de fenetre par horizon (strictement < forecastDate)
        var ma1996h6 = findRecord(result, "Morocco", 1996, 6);
        var ma1996h3 = findRecord(result, "Morocco", 1996, 3);
        assertEquals(LocalDate.of(1996, 5, 1), ma1996h6.forecastDate());
        assertEquals(6, ma1996h6.features().get("months_count")); // nov..avr
        assertEquals(LocalDate.of(1996, 8, 1), ma1996h3.forecastDate());
        assertEquals(9, ma1996h3.features().get("months_count")); // nov..jul
        assertEquals(LocalDate.of(1996, 10, 1), ma1996.forecastDate());
        assertEquals(11, ma1996.features().get("months_count")); // nov..sep
    }

    private DatasetCsvPipeline.TrainingRecord findRecord(DatasetCsvPipeline.PipelineResult res,
                                                         String pays, int year, int horizon) {
        return res.trainingRecords().stream()
                .filter(r -> r.pays().equals(pays) && r.campaignYear() == year && r.horizonMonths() == horizon)
                .findFirst()
                .orElseThrow();
    }
}
