package ma.olivesmart.forecastplanning.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Calcule dynamiquement les avertissements a partir des metriques reelles du modele actif
 * (GET /ml/metrics sur yield-ml-worker), sans texte de score ecrit en dur.
 */
@Component
public class ModelWarningsCalculator {

    @SuppressWarnings("unchecked")
    public List<String> computeWarnings(Map<String, Object> metrics, String country) {
        List<String> warnings = new ArrayList<>();
        if (metrics == null || metrics.isEmpty()) {
            warnings.add("Metriques du modele actif indisponibles.");
            return warnings;
        }

        Double mae = toDouble(metrics.get("mae"));
        Double rmse = toDouble(metrics.get("rmse"));
        Double baseMae = toDouble(metrics.get("baselineY1Mae"));
        Double baseRmse = toDouble(metrics.get("baselineY1Rmse"));
        if (mae != null && baseMae != null && mae > baseMae) {
            warnings.add(String.format(
                    "Performance globale: MAE XGBoost (%.1f) moins bonne que la baseline y1 (%.1f).",
                    mae, baseMae));
        }
        if (rmse != null && baseRmse != null && rmse > baseRmse) {
            warnings.add(String.format(
                    "Performance globale: RMSE XGBoost (%.1f) moins bonne que la baseline y1 (%.1f).",
                    rmse, baseRmse));
        }

        Double globalCov = toDouble(metrics.get("actualCoverage90"));
        if (globalCov != null && globalCov < 0.90) {
            warnings.add(String.format(
                    "Couverture globale reelle de l'intervalle (%.1f%%) inferieure a la cible de 90%%.",
                    globalCov * 100.0));
        }

        Object byCountryObj = metrics.get("byCountry");
        if (country != null && byCountryObj instanceof Map<?, ?> byCountry) {
            Object countryMetricsObj = byCountry.get(country);
            if (countryMetricsObj instanceof Map<?, ?> cm) {
                Double cCov = toDouble(cm.get("actualCoverage90"));
                if (cCov != null && cCov < 0.90) {
                    warnings.add(String.format(
                            "Couverture reelle pour %s (%.1f%%) inferieure a la cible de 90%%.",
                            country, cCov * 100.0));
                }
                Double cMae = toDouble(cm.get("mae"));
                Double cBaseMae = toDouble(cm.get("baselineY1Mae"));
                if (cMae != null && cBaseMae != null && cMae > cBaseMae) {
                    warnings.add(String.format(
                            "Pour %s: MAE XGBoost (%.1f) moins bonne que la baseline y1 (%.1f).",
                            country, cMae, cBaseMae));
                }
            }
        }
        return warnings;
    }

    private Double toDouble(Object o) {
        if (o instanceof Number n) return n.doubleValue();
        return null;
    }
}
