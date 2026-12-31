package com.example.Qatu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import com.example.Qatu.service.impl.HeatmapService;
import com.example.Qatu.dto.HeatmapResponseDTO;
import com.example.Qatu.dto.UmbralRequestDTO;
import com.example.Qatu.dto.CategoriaResponseDTO;
import com.example.Qatu.dto.PaginaResponseDTO;
import com.example.Qatu.dto.VendedorPerfilDTO;
import com.example.Qatu.dto.VendedorPublicoDTO;
import com.example.Qatu.dto.VendedorResponseDTO;
import com.example.Qatu.exception.DuplicateResourceException;
import com.example.Qatu.exception.InvalidCredentialsException;
import com.example.Qatu.job.InactividadVendedorJob;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.security.AuthService;
import com.example.Qatu.security.CustomUserDetails;
import com.example.Qatu.security.JwtTokenUtil;
import com.example.Qatu.service.IAdministradorService;
import com.example.Qatu.service.ICategoriaService;
import com.example.Qatu.service.IUsuarioObservadorService;
import com.example.Qatu.service.IVendedorService;
import com.example.Qatu.service.impl.ProductoService;

// Usa la seguridad, el JSON y el manejo de errores reales; solo simula los servicios
@SpringBootTest
@AutoConfigureMockMvc
class ApiSeguridadYErroresTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private IVendedorService vendedorService;
    @MockitoBean private IAdministradorService administradorService;
    @MockitoBean private IUsuarioObservadorService observadorService;
    @MockitoBean private ProductoService productoService;
    @MockitoBean private HeatmapService heatmapService;
    @MockitoBean private AuthService authService;
    @MockitoBean private ICategoriaService categoriaService;
    @MockitoBean private JwtTokenUtil jwtTokenUtil;
    @MockitoBean private InactividadVendedorJob job;

    private static final String OBSERVADOR_JSON = """
            {"nombre":"Ana","dni":"12345678","email":"ana@email.com",
             "telefono":"987654321","password":"Password1","confirmPassword":"Password1"}
            """;

    private static CustomUserDetails usuario(int id, String rol) {
        return new CustomUserDetails(id, rol + "@qatu.com", "x", rol, rol,
                List.of(new SimpleGrantedAuthority(rol)));
    }

    @BeforeEach
    void setUp() {
        Vendedor vendedor = new Vendedor();
        vendedor.setId(1);
        vendedor.setNombre("Carlos");
        vendedor.setEmail("privado@email.com");
        vendedor.setTelefono("987654321");
        vendedor.setEstado(EstadoVendedor.ACTIVO);
        vendedor.setVisible(true);

        when(vendedorService.findById(1)).thenReturn(vendedor);
        when(vendedorService.listar(0, 20)).thenReturn(PaginaResponseDTO.<VendedorResponseDTO>builder()
                .contenido(List.of(VendedorResponseDTO.builder()
                        .id(1).email("privado@email.com").build()))
                .totalElementos(1).build());
        when(vendedorService.obtenerPublico(1))
                .thenReturn(VendedorPublicoDTO.builder().id(1).nombre("Carlos").build());
        when(vendedorService.obtenerPerfil(any(), anyBoolean()))
                .thenReturn(new VendedorPerfilDTO());
    }

    // ══ Privacidad ════════════════════════════════════════════════════════════

    @ParameterizedTest
    @ValueSource(strings = { "VENDEDOR", "USUARIO_OBSERVADOR" })
    @DisplayName("Solo el admin puede listar vendedores con sus datos de contacto")
    void listado_denegado(String rol) throws Exception {
        mvc.perform(get("/api/vendedores").with(user(usuario(1, rol))))
                .andExpect(status().isForbidden());
        verify(vendedorService, never()).listar(anyInt(), anyInt());
    }

    @Test
    @DisplayName("El admin puede listar vendedores")
    void listado_admin() throws Exception {
        mvc.perform(get("/api/vendedores").with(user(usuario(9, "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].email").value("privado@email.com"));
    }

    @Test
    @DisplayName("El admin y el propio vendedor ven todos los datos, incluido visible")
    void detalle_accesoCompleto() throws Exception {
        for (CustomUserDetails u : List.of(usuario(9, "ADMIN"), usuario(1, "VENDEDOR"))) {
            mvc.perform(get("/api/vendedores/1").with(user(u)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("privado@email.com"))
                    .andExpect(jsonPath("$.telefono").value("987654321"))
                    .andExpect(jsonPath("$.visible").value(true));
            mvc.perform(get("/api/vendedores/1/perfil").with(user(u))).andExpect(status().isOk());
        }
        verify(vendedorService, times(2)).obtenerPerfil(1, true);
    }

    @Test
    @DisplayName("Los demás solo ven datos públicos, aunque su id coincida con el del vendedor")
    void detalle_publico() throws Exception {
        for (CustomUserDetails u : List.of(
                usuario(1, "USUARIO_OBSERVADOR"), usuario(2, "VENDEDOR"))) {
            mvc.perform(get("/api/vendedores/1").with(user(u)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nombre").value("Carlos"))
                    .andExpect(jsonPath("$.email").doesNotExist())
                    .andExpect(jsonPath("$.telefono").doesNotExist())
                    .andExpect(jsonPath("$.estado").doesNotExist());
            mvc.perform(get("/api/vendedores/1/perfil").with(user(u))).andExpect(status().isOk());
        }
        verify(vendedorService, never()).findById(any());
        verify(vendedorService, times(2)).obtenerPerfil(1, false);
    }

    @Test
    @DisplayName("El catálogo completo es solo para el admin y el propio vendedor")
    void catalogo() throws Exception {
        for (CustomUserDetails u : List.of(usuario(9, "ADMIN"), usuario(1, "VENDEDOR"),
                usuario(1, "USUARIO_OBSERVADOR"), usuario(2, "VENDEDOR"))) {
            mvc.perform(get("/api/productos/1/productos").with(user(u)))
                    .andExpect(status().isOk());
        }
        verify(productoService, times(2)).listarProductosActivos(1, true, 0, 10);
        verify(productoService, times(2)).listarProductosActivos(1, false, 0, 10);
    }

    // ══ Entradas inválidas ════════════════════════════════════════════════════

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"nuevoEstado\":\"XXX\"}", "{\"nuevoEstado\":1}", "{\"nuevoEstado\":\"1\"}", "{" })
    @DisplayName("Un enum inválido o numérico y un JSON roto devuelven 400 sin detalles internos")
    void jsonInvalido(String json) throws Exception {
        mvc.perform(patch("/api/admin/vendedores/1/estado").with(user(usuario(9, "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("com.example"))))
                .andExpect(content().string(not(containsString("JSON parse"))));
        verify(administradorService, never()).cambiarEstadoVendedor(any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"umbralRojo\":10.7,\"umbralAmarillo\":5}", "{\"umbralRojo\":\"10\",\"umbralAmarillo\":5}",
            "{\"umbralRojo\":true,\"umbralAmarillo\":5}", "{\"umbralRojo\":10,\"umbralAmarillo\":null}",
            "{\"umbralRojo\":10}", "{\"umbralRojo\":51,\"umbralAmarillo\":5}",
            "{\"umbralRojo\":10,\"umbralAmarillo\":0}" })
    @DisplayName("Los umbrales solo aceptan enteros dentro de los límites")
    void umbralInvalido(String json) throws Exception {
        mvc.perform(patch("/api/admin/heatmap/umbral").with(user(usuario(9, "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(heatmapService);
    }

    @Test
    @DisplayName("Los umbrales se guardan a nombre del administrador y devuelven el mapa")
    void umbralValido() throws Exception {
        UmbralRequestDTO dto = new UmbralRequestDTO(12, 6);
        when(heatmapService.actualizarUmbral(dto, 9))
                .thenReturn(new HeatmapResponseDTO(List.of(), 12, 6, LocalDateTime.now()));
        mvc.perform(patch("/api/admin/heatmap/umbral").with(user(usuario(9, "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"umbralRojo\":12,\"umbralAmarillo\":6}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.umbralRojo").value(12))
                .andExpect(jsonPath("$.umbralAmarillo").value(6));
    }

    @Test
    @DisplayName("El nombre del enum se sigue aceptando")
    void enumPorNombre() throws Exception {
        mvc.perform(patch("/api/admin/vendedores/1/estado").with(user(usuario(9, "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nuevoEstado\":\"ACTIVO\"}"))
                .andExpect(status().isOk());
        verify(administradorService).cambiarEstadoVendedor(1, EstadoVendedor.ACTIVO);
    }

    @Test
    @DisplayName("Un enum inválido en la URL devuelve 400")
    void parametroInvalido() throws Exception {
        mvc.perform(get("/api/admin/vendedores?estado=XXX").with(user(usuario(9, "ADMIN"))))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("com.example"))));
    }

    @Test
    @DisplayName("Los errores de validación se informan por campo, también el del horario")
    void erroresPorCampo() throws Exception {
        mvc.perform(post("/api/auth/register/vendedor").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Ana","dni":"abc","email":"ana@email.com",
                                 "telefono":"987654321","password":"Password1",
                                 "confirmPassword":"Password1","tipoMovilidad":"FIJO",
                                 "horarioInicio":"08:00","horarioFin":"08:00",
                                 "nombreCategoria":"COMIDA"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.dni").exists())
                .andExpect(jsonPath("$.campos.horarioFin").exists());
    }

    @Test
    @DisplayName("El token FCM se valida, y null sigue sirviendo para borrarlo")
    void fcmToken() throws Exception {
        when(jwtTokenUtil.getIdUsuarioFromToken(any())).thenReturn(1);

        mvc.perform(patch("/api/vendedores/mi-fcm-token").with(user(usuario(1, "VENDEDOR")))
                        .header("Authorization", "token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fcmToken\":\" \"}"))
                .andExpect(status().isBadRequest());
        verify(vendedorService, never()).actualizarFcmToken(any(), any());

        mvc.perform(patch("/api/vendedores/mi-fcm-token").with(user(usuario(1, "VENDEDOR")))
                        .header("Authorization", "token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fcmToken\":null}"))
                .andExpect(status().isOk());
        verify(vendedorService).actualizarFcmToken(1, null);
    }

    // ══ Errores ═══════════════════════════════════════════════════════════════

    private void registrarObservador(RuntimeException error, int estado, String detalle)
            throws Exception {
        when(observadorService.registrarUsuarioObservador(any())).thenThrow(error);
        mvc.perform(post("/api/auth/register/observador")
                        .contentType(MediaType.APPLICATION_JSON).content(OBSERVADOR_JSON))
                .andExpect(status().is(estado))
                .andExpect(jsonPath("$.detail", containsString(detalle)))
                .andExpect(content().string(not(containsString("SQL-INTERNO"))));
    }

    @Test
    @DisplayName("Un dato duplicado detectado por el servicio devuelve 409")
    void duplicado_servicio() throws Exception {
        registrarObservador(new DuplicateResourceException("El DNI ya está registrado"),
                409, "El DNI ya está registrado");
    }

    @Test
    @DisplayName("Un duplicado detectado por la base devuelve 409 sin mostrar el SQL")
    void duplicado_baseDeDatos() throws Exception {
        registrarObservador(new DataIntegrityViolationException("SQL-INTERNO",
                new SQLException("SQL-INTERNO", "23505")), 409, "ya está registrado");
    }

    @Test
    @DisplayName("Otros errores de integridad no se confunden con un duplicado")
    void otroErrorDeIntegridad() throws Exception {
        registrarObservador(new DataIntegrityViolationException("SQL-INTERNO",
                new SQLException("SQL-INTERNO", "23502")), 500, "error interno");
    }

    @Test
    @DisplayName("Un error inesperado devuelve un 500 genérico")
    void errorInesperado() throws Exception {
        registrarObservador(new IllegalStateException("SQL-INTERNO"), 500, "error interno");
    }

    @Test
    @DisplayName("Las credenciales inválidas devuelven 401")
    void loginInvalido() throws Exception {
        when(authService.autenticar(any()))
                .thenThrow(new InvalidCredentialsException("Credenciales inválidas"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.com\",\"password\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Los errores de ruta, método y tipo de contenido no responden 500")
    void erroresHttp() throws Exception {
        mvc.perform(get("/api/nada").with(user(usuario(9, "ADMIN"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("La ruta solicitada no existe"));
        mvc.perform(delete("/api/mapa/heatmap").with(user(usuario(9, "ADMIN"))))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("GET")))
                .andExpect(jsonPath("$.errorType").value("HttpError"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    @DisplayName("Un carácter que la base no admite devuelve 400")
    void caracterNoValido() throws Exception {
        when(observadorService.registrarUsuarioObservador(any()))
                .thenThrow(new RuntimeException(new SQLException("x", "22021")));
        mvc.perform(post("/api/auth/register/observador")
                        .contentType(MediaType.APPLICATION_JSON).content(OBSERVADOR_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(not(containsString("SQL"))));
    }

    @Test
    @DisplayName("Los 401 y 403 usan el mismo formato que los demás errores")
    void errores_formatoUnico() throws Exception {
        mvc.perform(get("/api/vendedores"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value(containsString("Inicia sesión")))
                .andExpect(jsonPath("$.errorType").value("AuthError"));
        mvc.perform(get("/api/vendedores").with(user(usuario(1, "VENDEDOR"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value(containsString("No tienes permiso")))
                .andExpect(jsonPath("$.errorType").value("AccessDenied"));
    }

    @Test
    @DisplayName("Las categorías se pueden consultar sin iniciar sesión")
    void categorias_publicas() throws Exception {
        when(categoriaService.listar()).thenReturn(List.of(
                new CategoriaResponseDTO(1, "COMIDA", "Alimentos", "icons/comida.png")));

        mvc.perform(get("/api/categorias"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("COMIDA"));
    }
}
