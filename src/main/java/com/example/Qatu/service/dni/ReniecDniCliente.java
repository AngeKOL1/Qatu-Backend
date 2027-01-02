package com.example.Qatu.service.dni;

import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.example.Qatu.config.DniDigitalConfig;
import com.example.Qatu.exception.ServicioNoDisponibleException;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Habla con el verificador del DNI digital de RENIEC (protocolo OpenID4VP).
// Guías: https://identidad.reniec.gob.pe/dnid
@Component
@Slf4j
public class ReniecDniCliente {

    static final String DATO_DNI = "CUI_DNI";

    private final DniDigitalConfig config;
    private final RestClient http;
    private final JsonMapper json = JsonMapper.builder().build();

    public ReniecDniCliente(DniDigitalConfig config) {
        this.config = config;
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder()
                        .connectTimeout(config.getEsperaConexion())
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build());
        fabrica.setReadTimeout(config.getEsperaRespuesta());
        this.http = RestClient.builder().requestFactory(fabrica).build();
    }

    // No se envía ningún dato del usuario: solo qué se le va a pedir en su teléfono
    public SolicitudDni iniciar(String nonce) {
        ResponseEntity<String> respuesta = llamar(() -> http.post()
                .uri(config.getUrl() + "/vp-request")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(json.writeValueAsString(Map.of(
                        "clientId", config.getClienteId(),
                        "nonce", nonce,
                        "presentationDefinition", soloNumeroDeDni())))
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> { })
                .toEntity(String.class));

        JsonNode cuerpo = leer(respuesta.getBody());
        String transaccionId = cuerpo.path("transactionId").asString("");
        String requestUri = cuerpo.path("requestUri").asString("");
        long vence = cuerpo.path("expiresAt").asLong(0);
        if (!respuesta.getStatusCode().is2xxSuccessful()
                || transaccionId.isEmpty() || requestUri.isEmpty() || vence == 0) {
            log.error("RENIEC no creó la solicitud del DNI digital: HTTP {} {}",
                    respuesta.getStatusCode().value(), cuerpo.path("errorCode").asString(""));
            throw noDisponible();
        }
        String enlace = "openid4vp://authorize?client_id=" + codificar(config.getClienteId())
                + "&request_uri=" + codificar(requestUri);
        return new SolicitudDni(transaccionId, enlace, Instant.ofEpochMilli(vence));
    }

    public RespuestaDni consultar(String transaccionId) {
        ResponseEntity<String> respuesta = llamar(() -> http.get()
                .uri(config.getUrl() + "/vp-result/{id}", transaccionId)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> { })
                .toEntity(String.class));

        int http = respuesta.getStatusCode().value();
        if (http >= 500) {
            log.error("RENIEC respondió HTTP {} al consultar un DNI digital", http);
            throw noDisponible();
        }
        JsonNode cuerpo = leer(respuesta.getBody());
        if (http == 404) {
            // Con 404 también avisa que la persona rechazó compartir sus datos
            return switch (cuerpo.path("errorCode").asString("")) {
                case "", "NO_VP_SUBMISSION", "INVALID_TRANSACTION_ID" ->
                        RespuestaDni.sin(RespuestaDni.Estado.EN_ESPERA);
                default -> RespuestaDni.sin(RespuestaDni.Estado.RECHAZADA);
            };
        }

        JsonNode resultados = cuerpo.path("vcResults");
        JsonNode resultado = resultados.path(0);
        // Se comprueban los dos estados: el de la entrega y el de la credencial (firma,
        // vigencia y revocación)
        if (http != 200 || resultados.size() != 1
                || !"SUCCESS".equals(cuerpo.path("vpResultStatus").asString(""))
                || !"SUCCESS".equals(resultado.path("verificationStatus").asString(""))) {
            log.warn("RENIEC no validó un DNI digital: HTTP {}, entrega {}, credencial {}", http,
                    cuerpo.path("vpResultStatus").asString(""),
                    resultado.path("verificationStatus").asString(""));
            return RespuestaDni.sin(RespuestaDni.Estado.NO_VALIDA);
        }
        return new RespuestaDni(RespuestaDni.Estado.RECIBIDA, resultado.path("vc").asString(""));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    // El perfil completo de RENIEC incluye domicilio, sexo o estado civil. Aquí solo
    // se pide el número, porque la norma exige pedir lo estrictamente necesario
    private Map<String, Object> soloNumeroDeDni() {
        List<String> algoritmos = List.of("EdDSA", "RS256");
        return Map.of(
                "id", "qatu-dni",
                "name", "Qatu",
                "purpose", "Confirmar que el DNI de tu cuenta de Qatu es tuyo",
                "input_descriptors", List.of(Map.of(
                        "id", "Dni Peruano SD credential",
                        "format", Map.of("vc+sd-jwt", Map.of(
                                "sd-jwt_alg_values", algoritmos,
                                "kb-jwt_alg_values", algoritmos)),
                        "constraints", Map.of("fields", List.of(
                                campo(config.getTipoCredencial(), "$.vct"),
                                campo(".+", "$.credentialSubject." + DATO_DNI, "$." + DATO_DNI))))));
    }

    private Map<String, Object> campo(String patron, String... rutas) {
        return Map.of("path", List.of(rutas),
                "filter", Map.of("type", "string", "pattern", patron));
    }

    private ResponseEntity<String> llamar(Supplier<ResponseEntity<String>> llamada) {
        try {
            return llamada.get();
        } catch (RestClientException e) {
            log.error("No se pudo conectar con el servicio del DNI digital de RENIEC", e);
            throw noDisponible();
        }
    }

    private JsonNode leer(String cuerpo) {
        try {
            return json.readTree(cuerpo == null || cuerpo.isBlank() ? "{}" : cuerpo);
        } catch (JacksonException e) {
            return json.createObjectNode();
        }
    }

    private String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    private ServicioNoDisponibleException noDisponible() {
        return new ServicioNoDisponibleException(
                "El servicio de RENIEC no responde ahora. Inténtalo más tarde");
    }
}
