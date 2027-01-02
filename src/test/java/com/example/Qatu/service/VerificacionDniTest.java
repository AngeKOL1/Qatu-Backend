package com.example.Qatu.service;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.example.Qatu.config.DniDigitalConfig;
import com.example.Qatu.job.InactividadVendedorJob;
import com.example.Qatu.models.Categoria;
import com.example.Qatu.models.UsuarioObservador;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.Movilidad;
import com.example.Qatu.repository.CategoriaRepo;
import com.example.Qatu.repository.UsuarioObservadorRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.security.CustomUserDetails;
import com.example.Qatu.service.dni.ReniecSimulado;
import com.example.Qatu.service.dni.ReniecSimulado.Credencial;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Recorre la API completa con un RENIEC simulado: nunca sale a internet
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:verificaciondni;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.defer-datasource-initialization=true",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:geo-h2.sql",
        "qatu.dni-digital.emisor=" + ReniecSimulado.EMISOR,
        "qatu.dni-digital.cliente-id=" + ReniecSimulado.CLIENTE
})
@AutoConfigureMockMvc
class VerificacionDniTest {

    private static final String RUTA = "/api/verificacion-dni";
    private static final ReniecSimulado RENIEC = crearReniec();
    private static int contador = 10_000_000;

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate sql;
    @Autowired private VendedorRepo vendedorRepo;
    @Autowired private UsuarioObservadorRepo observadorRepo;
    @Autowired private CategoriaRepo categoriaRepo;
    @Autowired private DniDigitalConfig config;
    @MockitoBean private InactividadVendedorJob job;

    private final JsonMapper json = JsonMapper.builder().build();
    private String dni;
    private Vendedor vendedor;
    private CustomUserDetails cuenta;

    private static ReniecSimulado crearReniec() {
        try {
            return new ReniecSimulado();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void servidor(DynamicPropertyRegistry registro) {
        registro.add("qatu.dni-digital.url", RENIEC::url);
    }

    @AfterAll
    static void cerrar() {
        RENIEC.close();
    }

    @BeforeEach
    void preparar() {
        RENIEC.enEspera();
        RENIEC.vigenciaMs = 300_000;
        dni = String.valueOf(++contador);
        Categoria categoria = new Categoria();
        categoria.setNombre("Categoría " + dni);
        categoriaRepo.save(categoria);
        vendedor = new Vendedor();
        vendedor.setNombre("Vendedor");
        vendedor.setEmail("v" + dni + "@prueba.test");
        vendedor.setDni(dni);
        vendedor.setPassword("x");
        vendedor.setTelefono("9" + dni);
        vendedor.setTipoMovilidad(Movilidad.FIJO);
        vendedor.setHorarioInicio(LocalTime.of(8, 0));
        vendedor.setHorarioFin(LocalTime.of(18, 0));
        vendedor.setCategoria(categoria);
        vendedor = vendedorRepo.save(vendedor);
        cuenta = sesion(vendedor.getId(), "VENDEDOR");
    }

    private CustomUserDetails sesion(Integer id, String rol) {
        return new CustomUserDetails(id, rol + id, "x", "Nombre", rol,
                List.of(new SimpleGrantedAuthority(rol)));
    }

    private JsonNode iniciar(CustomUserDetails quien) throws Exception {
        return json.readTree(mvc.perform(post(RUTA).with(user(quien)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private ResultActions consultar(JsonNode inicio, CustomUserDetails quien) throws Exception {
        return mvc.perform(get(RUTA + "/" + inicio.path("id").asInt()).with(user(quien)));
    }

    private Object fecha(String tabla, Integer id) {
        return sql.queryForObject("SELECT dni_verificado_en FROM " + tabla + " WHERE id = ?", Object.class, id);
    }

    private Credencial credencial() {
        Credencial c = new Credencial();
        c.dni = dni;
        return c;
    }

    @Test
    @DisplayName("Un vendedor confirma su DNI y queda marcado, sin guardar lo que envió")
    void verificado() throws Exception {
        mvc.perform(get(RUTA).with(user(cuenta))).andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(true))
                .andExpect(jsonPath("$.verificado").value(false));

        JsonNode inicio = iniciar(cuenta);
        assertEquals("PENDIENTE", inicio.path("estado").asString());
        assertTrue(inicio.path("enlace").asString().startsWith(
                "openid4vp://authorize?client_id=did%3Aweb%3Averificador.prueba.test&request_uri=http%3A%2F%2F"));
        // El identificador que permite leer el resultado no sale del backend
        assertFalse(inicio.toString().contains(RENIEC.ultimaTransaccion));

        consultar(inicio, cuenta).andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.enlace").doesNotExist());

        RENIEC.comparte(credencial());
        consultar(inicio, cuenta).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("VERIFICADA"))
                .andExpect(content().string(not(containsString(dni))));
        assertNotNull(fecha("vendedores", vendedor.getId()));

        mvc.perform(get(RUTA).with(user(cuenta))).andExpect(jsonPath("$.verificado").value(true));
        mvc.perform(post(RUTA).with(user(cuenta))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/vendedores?tamanio=100").with(user(sesion(1, "ADMIN"))))
                .andExpect(jsonPath("$.contenido[?(@.id == " + vendedor.getId() + ")].dniVerificadoEn",
                        contains(notNullValue())));

        Map<String, Object> fila = sql.queryForMap(
                "SELECT * FROM verificaciones_dni WHERE id = ?", inicio.path("id").asInt());
        assertNotNull(fila.get("FIRMA"));
        assertFalse(fila.toString().contains(dni));
    }

    @Test
    @DisplayName("A RENIEC solo se le pide el número de DNI, sin enviar datos del usuario")
    void datosMinimos() throws Exception {
        iniciar(cuenta);
        String enviado = RENIEC.ultimaSolicitud.toString();
        assertFalse(enviado.contains(dni));
        assertTrue(RENIEC.nonce().length() >= 32);
        assertEquals(2, RENIEC.ultimaSolicitud.at("/presentationDefinition/input_descriptors/0/constraints/fields").size());
        for (String otro : List.of("DOMICILIO", "SEXO", "ESTADO_CIVIL", "PRENOMBRES", "FECHA_NACIMIENTO")) {
            assertFalse(enviado.contains(otro));
        }
    }

    @Test
    @DisplayName("Un observador también puede, aunque su id coincida con el de un vendedor")
    void observador() throws Exception {
        UsuarioObservador o = new UsuarioObservador();
        o.setNombre("Ana");
        o.setDni(dni);
        o.setEmail("o" + dni + "@prueba.test");
        o.setTelefono("8" + dni);
        o.setPassword("x");
        o = observadorRepo.save(o);
        CustomUserDetails ana = sesion(o.getId(), "USUARIO_OBSERVADOR");

        JsonNode inicio = iniciar(ana);
        Credencial c = credencial();
        c.claveComoDid = true;
        RENIEC.comparte(c);
        consultar(inicio, sesion(o.getId(), "VENDEDOR")).andExpect(status().isNotFound());
        consultar(inicio, ana).andExpect(jsonPath("$.estado").value("VERIFICADA"));
        assertNotNull(fecha("usuarios_observadores", o.getId()));
        assertNull(fecha("vendedores", vendedor.getId()));
    }

    @Test
    @DisplayName("El DNI digital de otra persona no verifica la cuenta")
    void noCoincide() throws Exception {
        JsonNode inicio = iniciar(cuenta);
        Credencial c = credencial();
        c.dni = "99999999";
        RENIEC.comparte(c);
        consultar(inicio, cuenta).andExpect(jsonPath("$.estado").value("NO_COINCIDE"))
                .andExpect(content().string(not(containsString("99999999"))));
        assertNull(fecha("vendedores", vendedor.getId()));
    }

    @Test
    @DisplayName("No se aceptan credenciales falsas, ajenas o repetidas aunque el servicio las dé por válidas")
    void enganios() throws Exception {
        List<Consumer<Credencial>> casos = List.of(
                c -> c.emisor = "did:web:atacante.test",
                c -> c.conCertificado = true,
                c -> c.tipo = "OtraCredencial",
                c -> c.nonce = "de-una-solicitud-anterior",
                c -> c.audiencia = "did:web:otro.test",
                c -> c.otroTelefono = true,
                c -> c.datoSinFirmar = true,
                c -> c.sinPrueba = true,
                c -> c.dni = "1234");
        for (int i = 0; i < casos.size(); i++) {
            JsonNode inicio = iniciar(cuenta);
            Credencial c = credencial();
            casos.get(i).accept(c);
            RENIEC.comparte(c);
            consultar(inicio, cuenta).andExpect(jsonPath("$.estado").value("NO_VALIDA"));
            assertNull(fecha("vendedores", vendedor.getId()), "caso " + i);
        }
    }

    @Test
    @DisplayName("Una credencial vencida, revocada o con firma incorrecta se rechaza")
    void noValida() throws Exception {
        for (String[] estados : new String[][] {
                { "FAILED", "INVALID" }, { "FAILED", "EXPIRED" }, { "SUCCESS", "REVOKED" }, { "FAILED", "SUCCESS" } }) {
            JsonNode inicio = iniciar(cuenta);
            RENIEC.entrega(estados[0], estados[1], credencial());
            consultar(inicio, cuenta).andExpect(jsonPath("$.estado").value("NO_VALIDA"));
        }
        assertNull(fecha("vendedores", vendedor.getId()));
    }

    @Test
    @DisplayName("Rechazar en el teléfono o dejar pasar el tiempo termina la verificación")
    void rechazadaOVencida() throws Exception {
        JsonNode rechazada = iniciar(cuenta);
        RENIEC.rechaza();
        consultar(rechazada, cuenta).andExpect(jsonPath("$.estado").value("RECHAZADA"));
        // Ya no cambia, aunque después llegue una respuesta válida
        RENIEC.comparte(credencial());
        consultar(rechazada, cuenta).andExpect(jsonPath("$.estado").value("RECHAZADA"));

        RENIEC.enEspera();
        RENIEC.vigenciaMs = -1000;
        consultar(iniciar(cuenta), cuenta).andExpect(jsonPath("$.estado").value("VENCIDA"));
    }

    @Test
    @DisplayName("Si RENIEC no responde se informa y la verificación sigue pendiente")
    void servicioCaido() throws Exception {
        JsonNode inicio = iniciar(cuenta);
        RENIEC.caido();
        consultar(inicio, cuenta).andExpect(status().isServiceUnavailable());
        mvc.perform(post(RUTA).with(user(cuenta))).andExpect(status().isServiceUnavailable());
        RENIEC.comparte(credencial());
        consultar(inicio, cuenta).andExpect(jsonPath("$.estado").value("VERIFICADA"));
    }

    @Test
    @DisplayName("Sin emisor configurado está apagada, y cada cuenta tiene un límite")
    void apagadaYLimite() throws Exception {
        config.setEmisor("");
        try {
            mvc.perform(get(RUTA).with(user(cuenta))).andExpect(jsonPath("$.disponible").value(false));
            mvc.perform(post(RUTA).with(user(cuenta))).andExpect(status().isServiceUnavailable());
        } finally {
            config.setEmisor(ReniecSimulado.EMISOR);
        }
        for (int i = 0; i < 10; i++) {
            iniciar(cuenta);
        }
        mvc.perform(post(RUTA).with(user(cuenta))).andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("Solo entran vendedores y observadores, cada uno a sus verificaciones")
    void permisos() throws Exception {
        mvc.perform(post(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(post(RUTA).with(user(sesion(1, "ADMIN")))).andExpect(status().isForbidden());
        JsonNode inicio = iniciar(cuenta);
        consultar(inicio, sesion(vendedor.getId() + 1000, "VENDEDOR")).andExpect(status().isNotFound());
    }
}
