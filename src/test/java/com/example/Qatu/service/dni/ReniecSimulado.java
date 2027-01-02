package com.example.Qatu.service.dni;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Jwks;
import io.jsonwebtoken.security.PublicJwk;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Imita el verificador de RENIEC y el teléfono con Perú Pass. Los DNI son inventados
public class ReniecSimulado implements AutoCloseable {

    public static final String EMISOR = "did:web:emisor.prueba.test";
    public static final String CLIENTE = "did:web:verificador.prueba.test";

    // Lo que cada prueba cambia para simular un engaño
    public static class Credencial {
        public String dni = "12345678";
        public String emisor = EMISOR;
        public String tipo = "DniPeruanoCredential";
        public String audiencia = CLIENTE;
        public String nonce;
        public boolean conCertificado;
        public boolean otroTelefono;
        public boolean datoSinFirmar;
        public boolean claveComoDid;
        public boolean sinPrueba;
    }

    private final HttpServer servidor;
    private final JsonMapper json = JsonMapper.builder().build();
    private final KeyPair telefono = Jwts.SIG.EdDSA.keyPair().build();
    private final KeyPair ajeno = Jwts.SIG.EdDSA.keyPair().build();

    public volatile JsonNode ultimaSolicitud;
    public volatile String ultimaTransaccion;
    public volatile int estadoHttp;
    public volatile String respuesta;
    public volatile long vigenciaMs = 300_000;

    public ReniecSimulado() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.createContext("/v1/verify/vp-request", this::crear);
        servidor.createContext("/v1/verify/vp-result/", this::resultado);
        servidor.start();
        enEspera();
    }

    public String url() {
        return "http://localhost:" + servidor.getAddress().getPort() + "/v1/verify";
    }

    public String nonce() {
        return ultimaSolicitud.path("nonce").asString("");
    }

    // ── Respuestas ────────────────────────────────────────────────────────────

    public void enEspera() {
        responder(404, Map.of("errorCode", "NO_VP_SUBMISSION", "errorMessage", "No VP submission found"));
    }

    public void rechaza() {
        responder(404, Map.of("errorCode", "access_denied",
                "errorMessage", "The user has declined to share their credentials at this time."));
    }

    public void caido() {
        responder(503, Map.of());
    }

    public void comparte(Credencial credencial) {
        entrega("SUCCESS", "SUCCESS", credencial);
    }

    public void entrega(String entrega, String estado, Credencial credencial) {
        if (credencial.nonce == null) {
            credencial.nonce = nonce();
        }
        responder(200, Map.of("transactionId", String.valueOf(ultimaTransaccion), "vpResultStatus", entrega,
                "vcResults", List.of(Map.of("vc", firmar(credencial), "verificationStatus", estado))));
    }

    // ── Credencial SD-JWT ─────────────────────────────────────────────────────

    public String firmar(Credencial c) {
        String dato = base64(json.writeValueAsString(List.of("sal", "CUI_DNI", c.dni)));
        PublicJwk<?> clave = Jwks.builder().key(telefono.getPublic()).build();
        String jwk = Jwks.UNSAFE_JSON(clave);
        Map<String, Object> cnf = c.claveComoDid
                ? Map.of("kid", "did:jwk:" + base64(jwk) + "#0")
                : Map.of("jwk", json.readTree(jwk));

        Map<String, Object> cabecera = new LinkedHashMap<>(Map.of("typ", "vc+sd-jwt", "alg", "EdDSA"));
        if (c.conCertificado) {
            cabecera.put("x5c", List.of("MIIB"));
        }
        String credencial = base64(json.writeValueAsString(cabecera)) + "."
                + base64(json.writeValueAsString(Map.of(
                        "iss", c.emisor, "vct", c.tipo, "_sd_alg", "sha-256",
                        "cnf", cnf,
                        "credentialSubject", Map.of("_sd",
                                List.of(c.datoSinFirmar ? resumen("otro") : resumen(dato))))))
                + "." + base64("firma-que-valida-reniec");
        String presentado = credencial + "~" + dato + "~";
        if (c.sinPrueba) {
            return presentado;
        }
        return presentado + Jwts.builder()
                .header().type("kb+jwt").and()
                .audience().add(c.audiencia).and()
                .claim("nonce", c.nonce)
                .claim("sd_hash", resumen(presentado))
                .signWith(c.otroTelefono ? ajeno.getPrivate() : telefono.getPrivate(), Jwts.SIG.EdDSA)
                .compact();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void crear(HttpExchange e) throws IOException {
        JsonNode solicitud = json.readTree(e.getRequestBody().readAllBytes());
        if (estadoHttp >= 500) {
            enviar(e, estadoHttp, "{}");
            return;
        }
        ultimaSolicitud = solicitud;
        ultimaTransaccion = "txn_" + UUID.randomUUID();
        String id = "req_" + UUID.randomUUID();
        enviar(e, 201, json.writeValueAsString(Map.of("transactionId", ultimaTransaccion, "requestId", id,
                "expiresAt", System.currentTimeMillis() + vigenciaMs, "requestUri", url() + "/vp-request/" + id)));
    }

    private void resultado(HttpExchange e) throws IOException {
        boolean esLaUltima = e.getRequestURI().getPath().endsWith("/" + ultimaTransaccion);
        enviar(e, esLaUltima ? estadoHttp : 404, esLaUltima ? respuesta : "{}");
    }

    private void responder(int estado, Map<String, Object> cuerpo) {
        respuesta = json.writeValueAsString(cuerpo);
        estadoHttp = estado;
    }

    private void enviar(HttpExchange e, int estado, String cuerpo) throws IOException {
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().add("Content-Type", "application/json");
        e.sendResponseHeaders(estado, bytes.length);
        e.getResponseBody().write(bytes);
        e.close();
    }

    private static String base64(String valor) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(valor.getBytes(StandardCharsets.UTF_8));
    }

    private static String resumen(String valor) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256")
                    .digest(valor.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Override
    public void close() {
        servidor.stop(0);
    }
}
