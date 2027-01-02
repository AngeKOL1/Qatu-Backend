package com.example.Qatu.service.dni;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.example.Qatu.config.DniDigitalConfig;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Jwks;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Lee el número de DNI de una credencial que RENIEC ya validó (SD-JWT:
// credencial~dato~...~prueba) y comprueba lo que su servicio no garantiza:
//   - que la emitió RENIEC y no otro emisor con una firma propia
//   - que se respondió a esta solicitud, con el teléfono dueño de la credencial
@Component
@RequiredArgsConstructor
@Slf4j
public class LectorDniDigital {

    private static final String TIPO_PRUEBA = "kb+jwt";

    private final DniDigitalConfig config;
    private final JsonMapper json = JsonMapper.builder().build();

    private static class NoConfiable extends RuntimeException {
        NoConfiable(String motivo) {
            super(motivo);
        }
    }

    public Optional<DniConfirmado> leer(String credencial, String nonce) {
        try {
            return Optional.of(comprobar(credencial, nonce));
        } catch (NoConfiable e) {
            log.warn("DNI digital no aceptado: {}", e.getMessage());
        } catch (JwtException | JacksonException | IllegalArgumentException | GeneralSecurityException e) {
            // Sin el mensaje: podría incluir datos de la credencial
            log.warn("DNI digital no aceptado: {}", e.getClass().getSimpleName());
        }
        return Optional.empty();
    }

    private DniConfirmado comprobar(String credencial, String nonce) throws GeneralSecurityException {
        int corte = credencial.lastIndexOf('~');
        exigir(corte > 0 && corte < credencial.length() - 1, "falta la prueba del teléfono");
        String presentado = credencial.substring(0, corte + 1);
        String prueba = credencial.substring(corte + 1);
        String[] partes = presentado.split("~");
        String[] jwt = partes[0].split("\\.");
        exigir(jwt.length == 3, "formato desconocido");

        JsonNode cabecera = decodificar(jwt[0]);
        JsonNode datos = decodificar(jwt[1]);
        comprobarEmisor(cabecera, datos);
        comprobarPrueba(prueba, presentado, datos.path("cnf"), nonce);

        String dni = buscarDni(datos, Arrays.asList(partes).subList(1, partes.length));
        exigir(dni.matches("[0-9]{8}"), "no trae un número de DNI de 8 dígitos");
        return new DniConfirmado(dni, prueba);
    }

    private void comprobarEmisor(JsonNode cabecera, JsonNode datos) {
        // Con un certificado en la cabecera, el servicio de RENIEC valida la firma con ese
        // certificado sin comprobar de quién es, y "iss" podría ser falso
        exigir(!cabecera.has("x5c"), "la firma usa un certificado incluido en la credencial");
        String emisor = datos.path("iss").asString("");
        exigir(config.estaConfigurado() && config.getEmisor().trim().equals(emisor),
                "emisor distinto de QATU_DNI_DIGITAL_EMISOR: " + limpiar(emisor));
        exigir(config.getTipoCredencial().equals(datos.path("vct").asString("")),
                "tipo de credencial distinto: " + limpiar(datos.path("vct").asString("")));
    }

    private void comprobarPrueba(String prueba, String presentado, JsonNode cnf, String nonce)
            throws GeneralSecurityException {
        exigir(TIPO_PRUEBA.equals(decodificar(prueba.split("\\.")[0]).path("typ").asString("")),
                "la prueba del teléfono no es del tipo esperado");
        Claims firmado = Jwts.parser()
                .verifyWith(clavePublica(cnf))
                .build()
                .parseSignedClaims(prueba)
                .getPayload();
        exigir(nonce.equals(firmado.get("nonce", String.class)), "responde a otra solicitud");
        exigir(firmado.getAudience() != null && firmado.getAudience().stream()
                .map(a -> a.replaceFirst("^decentralized_identifier:", ""))
                .anyMatch(config.getClienteId()::equals), "se hizo para otro verificador");
        exigir(resumen(presentado).equals(firmado.get("sd_hash", String.class)),
                "la prueba es de otra credencial");
    }

    // La credencial indica la clave del teléfono, directa o como did:jwk
    private PublicKey clavePublica(JsonNode cnf) {
        String jwk = cnf.has("jwk") ? cnf.path("jwk").toString() : null;
        String kid = cnf.path("kid").asString("");
        if (jwk == null && kid.startsWith("did:jwk:")) {
            jwk = texto(kid.substring("did:jwk:".length()).split("#")[0]);
        }
        exigir(jwk != null, "no indica la clave del teléfono");
        Key clave = Jwks.parser().build().parse(jwk).toKey();
        exigir(clave instanceof PublicKey, "la clave del teléfono no es pública");
        return (PublicKey) clave;
    }

    // Cada dato compartido es [sal, nombre, valor] y su resumen debe estar en la parte firmada
    private String buscarDni(JsonNode datos, List<String> compartidos) throws GeneralSecurityException {
        JsonNode sujeto = datos.path("credentialSubject");
        List<String> encontrados = new ArrayList<>();
        for (JsonNode nivel : List.of(datos, sujeto)) {
            if (nivel.has(ReniecDniCliente.DATO_DNI)) {
                encontrados.add(nivel.path(ReniecDniCliente.DATO_DNI).asString(""));
            }
        }
        for (String compartido : compartidos) {
            JsonNode dato = decodificar(compartido);
            if (dato.size() == 3 && ReniecDniCliente.DATO_DNI.equals(dato.path(1).asString(""))) {
                String resumen = resumen(compartido);
                exigir(contiene(datos.path("_sd"), resumen) || contiene(sujeto.path("_sd"), resumen),
                        "el DNI no es parte de la credencial firmada");
                encontrados.add(dato.path(2).asString(""));
            }
        }
        exigir(encontrados.size() == 1, "trae " + encontrados.size() + " números de DNI");
        return encontrados.getFirst();
    }

    private boolean contiene(JsonNode lista, String resumen) {
        for (JsonNode valor : lista) {
            if (resumen.equals(valor.asString(""))) {
                return true;
            }
        }
        return false;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void exigir(boolean condicion, String motivo) {
        if (!condicion) {
            throw new NoConfiable(motivo);
        }
    }

    // SHA-256 es el resumen por defecto de SD-JWT. Con otro, no coincidiría y se rechaza
    private String resumen(String valor) throws GeneralSecurityException {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.US_ASCII)));
    }

    private JsonNode decodificar(String base64) {
        return json.readTree(texto(base64));
    }

    private String texto(String base64) {
        return new String(Base64.getUrlDecoder().decode(base64), StandardCharsets.UTF_8);
    }

    // Lo escribe quien envía la credencial: sin saltos de línea ni textos largos en el registro
    private String limpiar(String valor) {
        String limpio = valor.replaceAll("[^\\x21-\\x7E]", "?");
        return limpio.substring(0, Math.min(limpio.length(), 200));
    }
}
