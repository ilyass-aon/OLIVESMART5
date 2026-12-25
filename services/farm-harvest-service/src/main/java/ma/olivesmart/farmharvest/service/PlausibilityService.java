package ma.olivesmart.farmharvest.service;

import ma.olivesmart.farmharvest.domain.PlausibilityStatus;
import org.springframework.stereotype.Service;

@Service
public class PlausibilityService {

    public PlausibilityStatus evaluate(double yieldKgHa) {
        if (yieldKgHa < 200.0 || yieldKgHa > 15000.0) {
            return PlausibilityStatus.ANOMALIE;
        }
        if (yieldKgHa < 500.0 || yieldKgHa > 10000.0) {
            return PlausibilityStatus.AVERTISSEMENT;
        }
        return PlausibilityStatus.OK;
    }
}
