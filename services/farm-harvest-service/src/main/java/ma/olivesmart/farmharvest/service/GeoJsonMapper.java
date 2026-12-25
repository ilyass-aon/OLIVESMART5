package ma.olivesmart.farmharvest.service;

import org.locationtech.jts.geom.*;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class GeoJsonMapper {
    private final GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);

    @SuppressWarnings("unchecked")
    public Polygon toPolygon(Map<String, Object> geoJson) {
        if (geoJson == null || !"Polygon".equals(geoJson.get("type"))) {
            throw new IllegalArgumentException("geoJsonPolygon.type doit etre 'Polygon'");
        }
        Object coordsObj = geoJson.get("coordinates");
        if (!(coordsObj instanceof List<?> rings) || rings.isEmpty()) {
            throw new IllegalArgumentException("geoJsonPolygon.coordinates invalide");
        }
        List<?> exterior = (List<?>) rings.get(0);
        if (exterior.size() < 4) {
            throw new IllegalArgumentException("Un polygone GeoJSON requiert au moins 4 points (anneau ferme)");
        }
        Coordinate[] coordinates = new Coordinate[exterior.size()];
        for (int i = 0; i < exterior.size(); i++) {
            List<?> point = (List<?>) exterior.get(i);
            double lon = ((Number) point.get(0)).doubleValue();
            double lat = ((Number) point.get(1)).doubleValue();
            coordinates[i] = new Coordinate(lon, lat);
        }
        if (!coordinates[0].equals2D(coordinates[coordinates.length - 1])) {
            throw new IllegalArgumentException("Le polygone GeoJSON doit etre ferme");
        }
        LinearRing shell = geometryFactory.createLinearRing(coordinates);
        return geometryFactory.createPolygon(shell);
    }

    public Map<String, Object> toGeoJson(Polygon polygon) {
        List<List<Double>> ring = new ArrayList<>();
        for (Coordinate c : polygon.getExteriorRing().getCoordinates()) {
            ring.add(List.of(c.getX(), c.getY()));
        }
        return Map.of(
                "type", "Polygon",
                "coordinates", List.of(ring)
        );
    }
}
