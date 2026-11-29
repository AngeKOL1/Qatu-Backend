package com.example.Qatu.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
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

// Servidor real: MockMvc no reproduce la redirección a /error que convertía el 403 en 401
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AccesoHttpTest {

    private static final String EMAIL = "ana@email.com";
    private static final String PERFIL = "/api/observadores/mi-perfil";

    @Autowired private TestRestTemplate rest;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockBean private UsuarioObservadorRepo observadorRepo;
    @MockBean private VendedorRepo vendedorRepo;
    @MockBean private AdministradorRepo administradorRepo;
    @MockBean private InactividadVendedorJob job;

    private UsuarioObservador observador;

    @BeforeEach
    void setUp() {
        observador = new UsuarioObservador();
        observador.setId(1);
        observador.setNombre("Ana");
        observador.setEmail(EMAIL);
        observador.setPassword(passwordEncoder.encode("Password1"));
        observador.setEstado(EstadoObservador.ACTIVO);

        when(observadorRepo.findByEmail(EMAIL)).thenReturn(Optional.of(observador));
        when(observadorRepo.findById(1)).thenReturn(Optional.of(observador));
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

        for (String ruta : new String[] { "/api/vendedores", "/api/admin/vendedores" }) {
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
}
