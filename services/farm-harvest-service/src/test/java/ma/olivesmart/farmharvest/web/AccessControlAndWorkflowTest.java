package ma.olivesmart.farmharvest.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.olivesmart.farmharvest.domain.*;
import ma.olivesmart.farmharvest.messaging.DomainEventPublisher;
import ma.olivesmart.farmharvest.messaging.HarvestValidatedEvent;
import ma.olivesmart.farmharvest.messaging.ParcelEvent;
import ma.olivesmart.farmharvest.repository.FarmRepository;
import ma.olivesmart.farmharvest.repository.HarvestRecordRepository;
import ma.olivesmart.farmharvest.repository.ParcelRepository;
import ma.olivesmart.farmharvest.repository.UserParcelRepository;
import ma.olivesmart.farmharvest.repository.UserRepository;
import ma.olivesmart.farmharvest.security.JwtAuthenticationFilter;
import ma.olivesmart.farmharvest.security.JwtService;
import ma.olivesmart.farmharvest.security.SecurityConfig;
import ma.olivesmart.farmharvest.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Polygon;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests de controle d'acces RS256, isolement par parcel_ids et validation P1.
 * Donnees utilisees : [SYNTHETIC_TEST_DATA].
 */
@WebMvcTest(controllers = {AuthController.class, FarmController.class, ParcelController.class, HarvestController.class})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        GlobalExceptionHandler.class,
        GeoJsonMapper.class,
        PlausibilityService.class,
        AuthService.class,
        FarmService.class,
        ParcelService.class,
        HarvestService.class,
        AccessControlAndWorkflowTest.TestJwtConfig.class
})
class AccessControlAndWorkflowTest {

    @TestConfiguration
    static class TestJwtConfig {
        @Bean
        JwtService jwtService() throws Exception {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            KeyPair kp = gen.generateKeyPair();
            return new JwtService(kp.getPrivate(), kp.getPublic(), 3600);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private GeoJsonMapper geoJsonMapper;

    @MockitoBean private UserRepository userRepository;
    @MockitoBean private UserParcelRepository userParcelRepository;
    @MockitoBean private FarmRepository farmRepository;
    @MockitoBean private ParcelRepository parcelRepository;
    @MockitoBean private HarvestRecordRepository harvestRepository;
    @MockitoBean private DomainEventPublisher eventPublisher;

    private UUID farmId;
    private UUID ownParcelId;
    private UUID otherParcelId;
    private Parcel ownParcel;
    private Parcel otherParcel;
    private HarvestRecord otherHarvest;
    private String farmerToken;
    private String agronomistToken;
    private String dsToken;
    private String adminToken;

    private static final Map<String, Object> SAMPLE_POLYGON = Map.of(
            "type", "Polygon",
            "coordinates", List.of(List.of(
                    List.of(-7.98, 31.62),
                    List.of(-7.97, 31.62),
                    List.of(-7.97, 31.63),
                    List.of(-7.98, 31.63),
                    List.of(-7.98, 31.62)
            ))
    );

    @BeforeEach
    void setUp() {
        farmId = UUID.randomUUID();
        ownParcelId = UUID.randomUUID();
        otherParcelId = UUID.randomUUID();
        Polygon poly = geoJsonMapper.toPolygon(SAMPLE_POLYGON);

        ownParcel = new Parcel(ownParcelId, farmId, "Parcelle A", "Picholine",
                IrrigationMode.GOUTTE_A_GOUTTE, 400, 3.5, poly, 31.625, -7.975, Instant.now());
        otherParcel = new Parcel(otherParcelId, farmId, "Parcelle B", "Menara",
                IrrigationMode.PLUVIAL, 300, 2.0, poly, 31.625, -7.975, Instant.now());
        otherHarvest = new HarvestRecord(UUID.randomUUID(), otherParcelId, 2026, LocalDate.of(2026, 11, 10),
                6000.0, 3000.0, PlausibilityStatus.OK, ValidationStatus.EN_ATTENTE, Instant.now());

        User farmer = new User(UUID.randomUUID(), "farmer1", "h", "f1@test.ma", Role.AGRICULTEUR, Instant.now());
        User agro = new User(UUID.randomUUID(), "agro1", "h", "a1@test.ma", Role.AGRONOME, Instant.now());
        User ds = new User(UUID.randomUUID(), "ds1", "h", "ds1@test.ma", Role.DATA_SCIENTIST, Instant.now());
        User admin = new User(UUID.randomUUID(), "admin1", "h", "adm@test.ma", Role.ADMIN, Instant.now());

        farmerToken = "Bearer " + jwtService.generateToken(farmer, List.of(ownParcelId.toString()));
        agronomistToken = "Bearer " + jwtService.generateToken(agro, List.of("*"));
        dsToken = "Bearer " + jwtService.generateToken(ds, List.of("*"));
        adminToken = "Bearer " + jwtService.generateToken(admin, List.of("*"));
    }

    @Test
    void unauthenticatedRequest_returns401() throws Exception {
        mockMvc.perform(get("/api/parcels"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("NON_AUTHENTIFIE"));
    }

    @Test
    void farmer_canReadOwnParcel_butCannotReadOrModifyOthersParcel() throws Exception {
        when(parcelRepository.findById(ownParcelId)).thenReturn(Optional.of(ownParcel));

        mockMvc.perform(get("/api/parcels/" + ownParcelId)
                        .header(HttpHeaders.AUTHORIZATION, farmerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ownParcelId.toString()));

        mockMvc.perform(get("/api/parcels/" + otherParcelId)
                        .header(HttpHeaders.AUTHORIZATION, farmerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCES_REFUSE"));

        mockMvc.perform(put("/api/parcels/" + otherParcelId)
                        .header(HttpHeaders.AUTHORIZATION, farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Pirate\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void farmer_cannotReadOrDeclareHarvestOnOthersParcel() throws Exception {
        when(harvestRepository.findById(otherHarvest.getId())).thenReturn(Optional.of(otherHarvest));

        mockMvc.perform(get("/api/harvests/" + otherHarvest.getId())
                        .header(HttpHeaders.AUTHORIZATION, farmerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/harvests?parcelId=" + otherParcelId)
                        .header(HttpHeaders.AUTHORIZATION, farmerToken))
                .andExpect(status().isForbidden());

        String body = objectMapper.writeValueAsString(Map.of(
                "parcelId", otherParcelId,
                "campaignYear", 2026,
                "harvestDate", "2026-11-15",
                "quantityKg", 5000
        ));
        mockMvc.perform(post("/api/harvests")
                        .header(HttpHeaders.AUTHORIZATION, farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void farmer_canDeclareHarvestOnOwnParcel() throws Exception {
        when(parcelRepository.findById(ownParcelId)).thenReturn(Optional.of(ownParcel));
        when(harvestRepository.save(any(HarvestRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        String body = objectMapper.writeValueAsString(Map.of(
                "parcelId", ownParcelId,
                "campaignYear", 2026,
                "harvestDate", "2026-11-15",
                "quantityKg", 14000
        ));
        mockMvc.perform(post("/api/harvests")
                        .header(HttpHeaders.AUTHORIZATION, farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.yieldKgHa").value(4000.0))
                .andExpect(jsonPath("$.plausibilityStatus").value("OK"))
                .andExpect(jsonPath("$.validationStatus").value("EN_ATTENTE"));
    }

    @Test
    void onlyAgronomistAndAdmin_canValidateHarvest() throws Exception {
        String body = "{\"approved\":true,\"comment\":\"Conforme\"}";

        mockMvc.perform(patch("/api/harvests/" + otherHarvest.getId() + "/validate")
                        .header(HttpHeaders.AUTHORIZATION, farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/harvests/" + otherHarvest.getId() + "/validate")
                        .header(HttpHeaders.AUTHORIZATION, dsToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        when(harvestRepository.findById(otherHarvest.getId())).thenReturn(Optional.of(otherHarvest));
        when(harvestRepository.save(any(HarvestRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(patch("/api/harvests/" + otherHarvest.getId() + "/validate")
                        .header(HttpHeaders.AUTHORIZATION, agronomistToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus").value("VALIDEE"));

        ArgumentCaptor<HarvestValidatedEvent> captor = ArgumentCaptor.forClass(HarvestValidatedEvent.class);
        verify(eventPublisher, times(1)).publishHarvestValidated(captor.capture());
        assertEquals(otherHarvest.getId(), captor.getValue().harvestId());
    }

    @Test
    void admin_canValidateHarvest() throws Exception {
        HarvestRecord pending = new HarvestRecord(UUID.randomUUID(), otherParcelId, 2026, LocalDate.of(2026, 11, 10),
                6000.0, 3000.0, PlausibilityStatus.OK, ValidationStatus.EN_ATTENTE, Instant.now());
        when(harvestRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
        when(harvestRepository.save(any(HarvestRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(patch("/api/harvests/" + pending.getId() + "/validate")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"comment\":\"Valide par admin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus").value("VALIDEE"));
    }

    @Test
    void agronomist_createParcel_publishesRegionFromFarm() throws Exception {
        Farm farm = new Farm(farmId, "Domaine Haouz", "Marrakech-Safi", UUID.randomUUID(), Instant.now());
        when(farmRepository.findById(farmId)).thenReturn(Optional.of(farm));
        when(parcelRepository.save(any(Parcel.class))).thenAnswer(inv -> inv.getArgument(0));

        String body = objectMapper.writeValueAsString(Map.of(
                "farmId", farmId,
                "name", "Parcelle Nord",
                "variety", "Picholine Marocaine",
                "irrigationMode", "GOUTTE_A_GOUTTE",
                "treeCount", 450,
                "areaHa", 3.5,
                "geoJsonPolygon", SAMPLE_POLYGON
        ));
        mockMvc.perform(post("/api/parcels")
                        .header(HttpHeaders.AUTHORIZATION, agronomistToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.centroidLat").value(31.625))
                .andExpect(jsonPath("$.centroidLon").value(-7.975));

        ArgumentCaptor<ParcelEvent> captor = ArgumentCaptor.forClass(ParcelEvent.class);
        verify(eventPublisher, times(1)).publishParcelCreated(captor.capture());
        assertEquals("Marrakech-Safi", captor.getValue().region());
    }

    @Test
    void farmer_cannotRegisterUsers() throws Exception {
        String body = "{\"username\":\"x\",\"password\":\"p\",\"email\":\"x@t.ma\",\"role\":\"ADMIN\"}";
        mockMvc.perform(post("/api/auth/register")
                        .header(HttpHeaders.AUTHORIZATION, farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }
}
