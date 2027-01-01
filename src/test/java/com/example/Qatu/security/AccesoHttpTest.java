package com.example.Qatu.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.Qatu.job.InactividadVendedorJob;
import com.example.Qatu.models.UsuarioObservador;
import com.example.Qatu.models.enums.EstadoObservador;
import com.example.Qatu.repository.UsuarioObservadorRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.AdministradorRepo;
import com.example.Qatu.repository.projection.CuentaObservadorProjection;
import com.example.Qatu.repository.projection.CuentaProjection;

// Servidor real: MockMvc no reproduce la redirección a /error que convertía el 403 en 401
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AccesoHttpTest {

    private static final String EMAIL = "ana@email.com";
    private static final String PERFIL = "/api/observadores/mi-perfil";

    @Autowired private TestRestTemplate rest;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private UsuarioObservadorRepo observadorRepo;
    @MockitoBean private VendedorRepo vendedorRepo;
    @MockitoBean private AdministradorRepo administradorRepo;
    @MockitoBean private InactividadVendedorJob job;

    private UsuarioObservador observador;

    @BeforeEach
    void setUp() {
        observador = new UsuarioObservador();
        observador.setId(1);
        observador.setNombre("Ana");
        observador.setEmail(EMAIL);
        observador.setPassword(passwordEncoder.encode("Password1"));
        observador.setEstado(EstadoObservador.ACTIVO);

        when(observadorRepo.findCuentaByEmail(EMAIL))
                .thenAnswer(inv -> Optional.of(new Cuenta(observador)));
        when(observadorRepo.findById(1)).thenReturn(Optional.of(observador));
    }

    // Refleja los cambios que cada test hace en el observador
    private record Cuenta(UsuarioObservador o) implements CuentaObservadorProjection {
        public Integer getId() { return o.getId(); }
        public String getNombre() { return o.getNombre(); }
        public String getEmail() { return o.getEmail(); }
        public String getPassword() { return o.getPassword(); }
        public EstadoObservador getEstado() { return o.getEstado(); }
    }

    private ResponseEntity<String> login() {
        return rest.postForEntity("/api/auth/login",
                Map.of("email", EMAIL, "password", "Password1"), String.class);
    }

    private String obtenerToken() {
        ResponseEntity<Map> respuesta = rest.postForEntity("/api/auth/login",
                Map.of("email", EMAIL, "password", "Password1"), Map.class);
        assertEquals(HttpStatus.OK, respuesta.getStatusCode());
        return (String) respuesta.getBody().get("token");
    }

    private ResponseEntity<String> get(String ruta, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange(ruta, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    @Test
    @DisplayName("Con sesión válida pero sin permiso se recibe 403")
    void sinPermiso() {
        String token = obtenerToken();

        for (String ruta : new String[] { "/api/vendedores", "/api/admin/vendedores",
                "/api/admin/vendedores/sin-senal" }) {
            ResponseEntity<String> respuesta = get(ruta, token);
            assertEquals(HttpStatus.FORBIDDEN, respuesta.getStatusCode());
            assertTrue(respuesta.getBody().contains("No tienes permiso"));
            assertTrue(respuesta.getBody().contains(ruta));
        }
    }

    @Test
    @DisplayName("Sin token o con un token inválido se sigue recibiendo 401")
    void sinSesion() {
        assertEquals(HttpStatus.UNAUTHORIZED, get("/api/vendedores", null).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, get("/api/vendedores", "invalido").getStatusCode());
    }

    @Test
    @DisplayName("Un observador bloqueado no puede iniciar sesión")
    void bloqueado_login() {
        observador.setEstado(EstadoObservador.BLOQUEADO);

        ResponseEntity<String> respuesta = login();

        assertEquals(HttpStatus.FORBIDDEN, respuesta.getStatusCode());
        assertTrue(respuesta.getBody().contains("Usuario deshabilitado"));
    }

    @Test
    @DisplayName("Si se bloquea a un observador con sesión abierta, su token deja de servir")
    void bloqueado_tokenExistente() {
        String token = obtenerToken();
        assertEquals(HttpStatus.OK, get(PERFIL, token).getStatusCode());

        observador.setEstado(EstadoObservador.BLOQUEADO);
        ResponseEntity<String> respuesta = get(PERFIL, token);
        assertEquals(HttpStatus.UNAUTHORIZED, respuesta.getStatusCode());
        assertTrue(respuesta.getBody().contains("Usuario deshabilitado"));

        // Al desbloquearlo, recupera el acceso
        observador.setEstado(EstadoObservador.ACTIVO);
        assertEquals(HttpStatus.OK, get(PERFIL, token).getStatusCode());
    }

    @Test
    @DisplayName("Un token no cambia de rol aunque otra cuenta use el mismo email")
    void tokenNoCambiaDeRol() {
        String token = obtenerToken();

        // Conflicto anterior a la corrección: un vendedor con el mismo email
        CuentaProjection vendedor = mock(CuentaProjection.class);
        when(vendedor.getId()).thenReturn(1);
        when(vendedor.getEmail()).thenReturn(EMAIL);
        when(vendedor.getPassword()).thenReturn("x");
        when(vendedorRepo.findCuentaByEmail(EMAIL)).thenReturn(Optional.of(vendedor));
        clearInvocations(vendedorRepo);

        assertEquals(HttpStatus.FORBIDDEN,
                get("/api/sugerencias/mis-sugerencias", token).getStatusCode());
        assertEquals(HttpStatus.OK, get(PERFIL, token).getStatusCode());
        // Solo se consulta la tabla del rol del token
        verify(vendedorRepo, never()).findCuentaByEmail(any());
    }

    @Test
    @DisplayName("Un token deja de servir si el email ahora pertenece a otro id")
    void tokenConOtroId() {
        String token = obtenerToken();
        observador.setId(2);

        assertEquals(HttpStatus.UNAUTHORIZED, get(PERFIL, token).getStatusCode());
    }

    @Test
    @DisplayName("Un token de una cuenta eliminada devuelve 401")
    void cuentaEliminada() {
        String token = obtenerToken();
        when(observadorRepo.findCuentaByEmail(EMAIL)).thenReturn(Optional.empty());

        assertEquals(HttpStatus.UNAUTHORIZED, get(PERFIL, token).getStatusCode());
    }

    @Test
    @DisplayName("Tras 5 contraseñas incorrectas responde 429, incluso con la correcta")
    void limiteDeIntentos() throws Exception {
        String email = "limite@email.com";
        observador.setEmail(email);
        when(observadorRepo.findCuentaByEmail(email))
                .thenAnswer(inv -> Optional.of(new Cuenta(observador)));

        for (int i = 0; i < 5; i++) {
            assertEquals(HttpStatus.UNAUTHORIZED, rest.postForEntity("/api/auth/login",
                    Map.of("email", email, "password", "Incorrecta1"), String.class).getStatusCode());
        }

        // TestRestTemplate obedece Retry-After y esperaría los 15 minutos
        HttpResponse<String> respuesta = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(rest.getRootUri() + "/api/auth/login"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "{\"email\":\"" + email + "\",\"password\":\"Password1\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(429, respuesta.statusCode());
        assertTrue(respuesta.headers().firstValue("Retry-After").isPresent());
    }
}
