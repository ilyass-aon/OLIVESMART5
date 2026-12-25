package ma.olivesmart.farmharvest.service;

import ma.olivesmart.farmharvest.domain.PlausibilityStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlausibilityServiceTest {

    private final PlausibilityService service = new PlausibilityService();

    @ParameterizedTest
    @CsvSource({
            "0.0, ANOMALIE",
            "199.9, ANOMALIE",
            "200.0, AVERTISSEMENT",
            "499.9, AVERTISSEMENT",
            "500.0, OK",
            "4000.0, OK",
            "10000.0, OK",
            "10000.1, AVERTISSEMENT",
            "15000.0, AVERTISSEMENT",
            "15000.1, ANOMALIE",
            "25000.0, ANOMALIE"
    })
    void evaluate_respectsThresholds(double yieldKgHa, PlausibilityStatus expected) {
        assertEquals(expected, service.evaluate(yieldKgHa));
    }

    @Test
    void evaluate_nominalOliveYieldIsOk() {
        assertEquals(PlausibilityStatus.OK, service.evaluate(3850.5));
    }
}
