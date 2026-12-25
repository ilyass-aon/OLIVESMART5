package ma.olivesmart.datafeature.service;

import ma.olivesmart.datafeature.domain.FaostatReference;
import ma.olivesmart.datafeature.web.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class FaostatClient {
    private final RestClient restClient;
    private final String baseUrl;

    public FaostatClient(RestClient.Builder builder,
                         @Value("${app.external.faostat-url}") String baseUrl) {
        this.restClient = builder.build();
        this.baseUrl = baseUrl;
    }

    @SuppressWarnings("unchecked")
    public List<FaostatReference> fetchOliveYields(String countryCode, int startYear, int endYear) {
        String years = java.util.stream.IntStream.rangeClosed(startYear, endYear)
                .mapToObj(String::valueOf)
                .reduce((a, b) -> a + "," + b)
                .orElse(String.valueOf(startYear));
        String url = String.format("%s?area=%s&item=260&element=5412&year=%s&output_type=objects",
                baseUrl, countryCode, years);
        try {
            Map<String, Object> response = restClient.get().uri(url).retrieve().body(Map.class);
            if (response == null || !response.containsKey("data")) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "API_EXTERNE_INDISPONIBLE",
                        "Reponse FAOSTAT QCL invalide");
            }
            List<Map<String, Object>> rows = (List<Map<String, Object>>) response.get("data");
            List<FaostatReference> list = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                Object yearObj = row.get("Year");
                Object valObj = row.get("Value");
                if (yearObj == null || valObj == null) continue;
                int year = Integer.parseInt(String.valueOf(yearObj));
                // FAOSTAT element 5412 (hg/ha) -> kg/ha = value / 10.0
                double yieldKgHa = Double.parseDouble(String.valueOf(valObj)) / 10.0;
                list.add(new FaostatReference(UUID.randomUUID(), countryCode, year, "Olives", yieldKgHa, null));
            }
            return list;
        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "API_EXTERNE_INDISPONIBLE",
                    "API FAOSTAT QCL inaccessible: " + ex.getMessage());
        }
    }
}
