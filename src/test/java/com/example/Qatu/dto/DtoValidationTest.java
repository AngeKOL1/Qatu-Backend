package com.example.Qatu.dto;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.example.Qatu.models.enums.EstadoSugerencia;
import com.example.Qatu.models.enums.Movilidad;
import com.example.Qatu.models.enums.TipoZona;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

class DtoValidationTest {

    private static final Validator VALIDATOR =
            Validation.buildDefaultValidatorFactory().getValidator();

    // Campos con error
    private static Set<String> errores(Object dto) {
        return VALIDATOR.validate(dto).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    private static UsuarioObservadorRegisterDTO observador() {
        return new UsuarioObservadorRegisterDTO("Ana", "12345678", "ana@email.com",
                "987654321", "Password1", "Password1");
    }

    private static VendedorRegisterDTO vendedor() {
        VendedorRegisterDTO dto = new VendedorRegisterDTO();
        dto.setNombre("Angelo");
        dto.setEmail("angelo@email.com");
        dto.setPassword("Password1");
        dto.setConfirmPassword("Password1");
        dto.setDni("12345678");
        dto.setTelefono("987654321");
        dto.setTipoMovilidad(Movilidad.CARRITO);
        dto.setHorarioInicio(LocalTime.of(7, 0));
        dto.setHorarioFin(LocalTime.of(18, 0));
        dto.setNombreCategoria("COMIDA");
        return dto;
    }

    private static ZonaRequestDTO zona(List<List<Double>> coordenadas) {
        ZonaRequestDTO dto = new ZonaRequestDTO();
        dto.setNombre("Zona");
        dto.setTipoZona(TipoZona.RESTRINGIDA);
        dto.setCapacidadMaxima(0);
        dto.setCoordenadas(coordenadas);
        return dto;
    }

    // ══ Registros ═════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Los registros válidos se aceptan")
    void registros_validos() {
        assertEquals(Set.of(), errores(observador()));
        assertEquals(Set.of(), errores(vendedor()));
    }

    @Test
    @DisplayName("El observador no puede usar DNI, teléfono ni contraseña inválidos")
    void observador_invalido() {
        UsuarioObservadorRegisterDTO dto = observador();
        dto.setDni("abcdefgh");
        dto.setTelefono("abcdefghi");
        dto.setPassword("1");

        assertEquals(Set.of("dni", "telefono", "password"), errores(dto));
    }

    @Test
    @DisplayName("El vendedor no puede usar DNI, teléfono ni categoría inválidos")
    void vendedor_invalido() {
        VendedorRegisterDTO dto = vendedor();
        dto.setDni("1234567a");
        dto.setTelefono("123");
        dto.setNombreCategoria(" ");

        assertEquals(Set.of("dni", "telefono", "nombreCategoria"), errores(dto));
    }

    @Test
    @DisplayName("La contraseña se limita por bytes, no por caracteres")
    void password_limiteEnBytes() {
        UsuarioObservadorRegisterDTO dto = observador();

        dto.setPassword("a".repeat(72));
        assertEquals(Set.of(), errores(dto));

        dto.setPassword("ñ".repeat(37)); // 37 caracteres = 74 bytes
        assertEquals(Set.of("password"), errores(dto));
    }

    @Test
    @DisplayName("El horario puede cruzar la medianoche, pero no tener horas iguales")
    void horario() {
        VendedorRegisterDTO dto = vendedor();
        dto.setHorarioInicio(LocalTime.of(18, 0));
        dto.setHorarioFin(LocalTime.of(2, 0));
        assertEquals(Set.of(), errores(dto));

        dto.setHorarioFin(LocalTime.of(18, 0));
        assertEquals(Set.of("horarioFin"), errores(dto));
    }

    // ══ Productos ═════════════════════════════════════════════════════════════

    @ParameterizedTest
    @ValueSource(doubles = { 0.01, 2.5, 10.0, 1234.56, 99999999.99 })
    @DisplayName("Precios válidos")
    void precio_valido(double precio) {
        assertEquals(Set.of(), errores(new ProductoRegisterDTO("Pan", precio, null, null)));
        assertEquals(Set.of(), errores(new ProductoUpdateDTO("Pan", precio, null, null)));
    }

    @ParameterizedTest
    @ValueSource(doubles = { 0, -1, 0.001, 100000000.0, Double.NaN, Double.POSITIVE_INFINITY })
    @DisplayName("Precios inválidos, incluidos NaN e infinito")
    void precio_invalido(double precio) {
        assertEquals(Set.of("precio"), errores(new ProductoRegisterDTO("Pan", precio, null, null)));
        assertEquals(Set.of("precio"), errores(new ProductoUpdateDTO("Pan", precio, null, null)));
    }

    @Test
    @DisplayName("Los textos del producto respetan los límites de la base")
    void producto_textosLargos() {
        assertEquals(Set.of("nombre", "descripcion", "fotoUrl"), errores(new ProductoRegisterDTO(
                "x".repeat(101), 1.0, "x".repeat(201), "x".repeat(201))));
    }

    // ══ Zonas ═════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Un polígono cerrado y en rango se acepta")
    void poligono_valido() {
        assertEquals(Set.of(), errores(zona(List.of(
                List.of(-78.501, -7.163), List.of(-78.500, -7.163),
                List.of(-78.500, -7.164), List.of(-78.501, -7.163)))));
    }

    @Test
    @DisplayName("Los polígonos mal formados se rechazan sin lanzar excepciones")
    void poligono_invalido() {
        List<Double> a = List.of(0.0, 0.0);
        List<Double> b = List.of(1.0, 0.0);
        List<Double> c = List.of(1.0, 1.0);

        List<List<List<Double>>> casos = List.of(
                List.of(),                                        // vacío
                List.of(a, b, a),                                 // pocos puntos
                List.of(a, b, c, List.of(0.0, 1.0)),              // sin cerrar
                List.of(a, List.of(1.0), c, a),                   // punto incompleto
                List.of(a, List.of(1.0, 0.0, 5.0), c, a),         // punto con 3 valores
                List.of(a, List.of(500.0, 0.0), c, a),            // longitud fuera de rango
                List.of(a, List.of(0.0, 91.0), c, a),             // latitud fuera de rango
                List.of(a, List.of(Double.NaN, 0.0), c, a),       // NaN
                List.of(a, Arrays.asList(1.0, null), c, a),       // valor nulo
                Arrays.asList(a, null, c, a));                    // punto nulo

        casos.forEach(caso ->
                assertEquals(Set.of("coordenadas"), errores(zona(caso)), "Caso: " + caso));
    }

    // ══ Reportes, sugerencias y token ═════════════════════════════════════════

    @Test
    @DisplayName("El reporte solo acepta estados conocidos y respuestas de hasta 500 caracteres")
    void reporte() {
        for (String estado : List.of("ABIERTO", "EN_REVISION", "CERRADO")) {
            assertEquals(Set.of(), errores(new ActualizarReporteDTO(estado, null)));
        }
        assertEquals(Set.of("estado", "respuesta"),
                errores(new ActualizarReporteDTO("OTRO", "x".repeat(501))));
    }

    @Test
    @DisplayName("Una sugerencia solo se puede aceptar o ignorar")
    void sugerencia() {
        assertEquals(Set.of(), errores(new ResponderSugerenciaDTO(EstadoSugerencia.ACEPTADA)));
        assertEquals(Set.of(), errores(new ResponderSugerenciaDTO(EstadoSugerencia.IGNORADA)));
        assertEquals(Set.of("accion"), errores(new ResponderSugerenciaDTO(EstadoSugerencia.ENVIADA)));
        assertEquals(Set.of("accion"), errores(new ResponderSugerenciaDTO(null)));
    }

    @Test
    @DisplayName("El token FCM acepta null para borrarlo, pero no textos vacíos ni muy largos")
    void fcmToken() {
        assertEquals(Set.of(), errores(new FcmTokenRequestDTO(null)));
        assertEquals(Set.of(), errores(new FcmTokenRequestDTO("abc:123")));
        assertEquals(Set.of("fcmToken"), errores(new FcmTokenRequestDTO("")));
        assertEquals(Set.of("fcmToken"), errores(new FcmTokenRequestDTO("   ")));
        assertEquals(Set.of("fcmToken"), errores(new FcmTokenRequestDTO("x".repeat(501))));
    }

    // ══ Builders y toString ═══════════════════════════════════════════════════

    @Test
    @DisplayName("Los builders funcionan y conservan el evento por defecto")
    void builders() {
        assertEquals("ZONA_CONGESTIONADA", CongestionEventDTO.builder().build().getEvento());
        assertEquals("UBICACION_ACTUALIZADA", UbicacionEventDTO.builder().build().getEvento());
        assertEquals("ZONA_CONGESTIONADA", new CongestionEventDTO().getEvento());
        assertEquals(1, VendedorMapaDTO.builder().id(1).build().getId());
        assertEquals(1, VendedorPerfilDTO.builder().id(1).build().getId());
    }

    @Test
    @DisplayName("El toString no muestra contraseñas ni tokens")
    void toString_sinSecretos() {
        String secreto = "SECRETO-123";

        LoginRequestDTO login = new LoginRequestDTO();
        login.setPassword(secreto);

        UsuarioObservadorRegisterDTO observador = observador();
        observador.setPassword(secreto);
        observador.setConfirmPassword(secreto);

        VendedorRegisterDTO vendedor = vendedor();
        vendedor.setPassword(secreto);
        vendedor.setConfirmPassword(secreto);

        List.of(login, observador, vendedor,
                LoginResponseDTO.builder().token(secreto).build(),
                new FcmTokenRequestDTO(secreto))
                .forEach(dto -> assertFalse(dto.toString().contains(secreto), dto.getClass().getName()));
    }
}
