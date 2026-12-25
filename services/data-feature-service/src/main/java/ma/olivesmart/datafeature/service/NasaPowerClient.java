package ma.olivesmart.datafeature.service;

import ma.olivesmart.datafeature.domain.ClimateObservation;
import ma.olivesmart.datafeature.web.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.LocalDate;
import java.util.*;

@Component
public class NasaPowerClient {
    private final RestClient restClient;
    private final String baseUrl;

    public NasaPowerClient(RestClient.Builder builder,
                           @Value("${app.external.nasa-power-url}") String baseUrl) {
        this.restClient = builder.build();
        this.baseUrl = baseUrl;
    }

    @SuppressWarnings("unchecked")
    public List<ClimateObservation> fetchMonthly(UUID parcelId, double lat, double lon,
                                                 LocalDate startDate, LocalDate endDate) {
        String start = String.valueOf(startDate.getYear());
        String end = String.valueOf(endDate.getYear());
        String url = String.format(Locale.ROOT,
                "%s?parameters=T2M,T2M_MAX,T2M_MIN,PRECTOTCORR,RH2M,ALLSKY_SFC_SW_DWN&community=AG&longitude=%.4f&latitude=%.4f&start=%s&end=%s&format=JSON",
                baseUrl, lon, lat, start, end);
        try {
            Map<String, Object> response = restClient.get().uri(url).retrieve().body(Map.class);
            if (response == null || !response.containsKey("properties")) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "API_EXTERNE_INDISPONIBLE",
                        "Reponse NASA POWER invalide");
            }
            Map<String, Object> props = (Map<String, Object>) response.get("properties");
            Map<String, Map<String, Number>> params = (Map<String, Map<String, Number>>) props.get("parameter");
            if (params == null || !params.containsKey("T2M")) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "API_EXTERNE_INDISPONIBLE",
                        "Parametres NASA POWER absents");
            }

            List<ClimateObservation> list = new ArrayList<>();
            for (String ym : params.get("T2M").keySet()) {
                // Format mensuel NASA POWER : YYYYMM (13 = moyenne annuelle, ignoree)
                if (ym.length() != 6 || ym.endsWith("13")) continue;
                int year = Integer.parseInt(ym.substring(0, 4));
                int month = Integer.parseInt(ym.substring(4, 6));
                LocalDate date = LocalDate.of(year, month, 1);
                if (date.isBefore(startDate.withDayOfMonth(1)) || date.isAfter(endDate)) continue;

                Double t2m = clean(params.get("T2M"), ym);
                Double t2mMax = clean(params.get("T2M_MAX"), ym);
                Double t2mMin = clean(params.get("T2M_MIN"), ym);
                Double prec = clean(params.get("PRECTOTCORR"), ym);
                Double rh2m = clean(params.get("RH2M"), ym);
                Double ray = clean(params.get("ALLSKY_SFC_SW_DWN"), ym);

                list.add(new ClimateObservation(UUID.randomUUID(), parcelId, date,
                        t2m, t2mMin, t2mMax, prec, ray, rh2m, "NASA_POWER"));
            }
            return list;
        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "API_EXTERNE_INDISPONIBLE",
                    "Erreur lors de l'appel NASA POWER: " + ex.getMessage());
        }
    }

    private Double clean(Map<String, Number> map, String key) {
        if (map == null || map.get(key) == null) return null;
        double v = map.get(key).doubleValue();
        return v <= -990.0 ? null : v;
    }
}
