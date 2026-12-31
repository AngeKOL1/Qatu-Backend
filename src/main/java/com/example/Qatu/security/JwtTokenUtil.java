package com.example.Qatu.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class JwtTokenUtil implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final String HUELLA = "huella";
    private final long JWT_TOKEN_VALIDITY = 5 * 60 * 60 * 1000L; // 5 horas

    @Value("${jwt.secret}")
    private String secret;

    //  Genera la clave para firmar los tokens
    private SecretKey getSigningKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    //  Genera un token con roles e ID de usuario incluidos
    public String generateToken(UserDetails userDetails, Integer idUsuario) {
        Map<String, Object> claims = new HashMap<>();

        String roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(","));

        claims.put("role", roles);

        if (idUsuario != null) {
            claims.put("idUsuario", idUsuario);
        }

        if (userDetails instanceof CustomUserDetails cuenta) {
            claims.put(HUELLA, cuenta.getHuellaPassword());
        }

        return doGenerateToken(claims, userDetails.getUsername());
    }

    // Este método sigue existiendo, pero ya no se recomienda usarlo
    public String generateToken(UserDetails userDetails) {
        // Por compatibilidad: genera el token sin idUsuario
        return generateToken(userDetails, null);
    }

    //  Construcción del token con tiempo de expiración
    private String doGenerateToken(Map<String, Object> claims, String subject) {
        SecretKey key = getSigningKey();
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + JWT_TOKEN_VALIDITY))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    // Normaliza el token removiendo el prefijo Bearer si existe
    private String normalizeToken(String token) {
        if (token == null) return null;
        token = token.trim();
        if (token.startsWith("Bearer ")) return token.substring(7).trim();
        return token;
    }

    // Devuelve todos los claims del token
    public Claims getAllClaimsFromToken(String token) {
        token = normalizeToken(token);
        SecretKey key = getSigningKey();

        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    //  Obtiene un claim específico
    public <T> T getClaimFromToken(String token, Function<Claims, T> claimsResolver) {
        Claims claims = getAllClaimsFromToken(token);
        return claimsResolver.apply(claims);
    }

    // 🧑 Obtiene el username (correo)
    public String getUsernameFromToken(String token) {
        return getClaimFromToken(token, Claims::getSubject);
    }

    // ⏰ Obtiene la fecha de expiración
    public Date getExpirationDateFromToken(String token) {
        return getClaimFromToken(token, Claims::getExpiration);
    }

    // 🔍 Verifica si el token está expirado
    private boolean isTokenExpired(String token) {
        final Date expiration = getExpirationDateFromToken(token);
        return expiration.before(new Date());
    }

    // ✅ Valida que el token sea correcto
    public boolean validateToken(String token, UserDetails userDetails) {
        try {
            final String correo = getUsernameFromToken(token);
            return (correo != null &&
                    correo.equalsIgnoreCase(userDetails.getUsername()) &&
                    tieneContrasenaVigente(token, userDetails) &&
                    !isTokenExpired(token));
        } catch (Exception ex) {
            return false;
        }
    }

    // La contraseña no cambió desde que se emitió el token
    private boolean tieneContrasenaVigente(String token, UserDetails userDetails) {
        return !(userDetails instanceof CustomUserDetails cuenta)
                || cuenta.getHuellaPassword().equals(
                        getClaimFromToken(token, claims -> claims.get(HUELLA, String.class)));
    }

    // Obtiene el rol con el que se emitió el token
    public String getRolFromToken(String token) {
        return getClaimFromToken(token, claims -> claims.get("role", String.class));
    }

    // 🆔 Obtiene el ID del usuario desde el token
    public Integer getIdUsuarioFromToken(String token) {
        Claims claims = getAllClaimsFromToken(token);
        Object idClaim = claims.get("idUsuario");
        if (idClaim == null) return null;

        if (idClaim instanceof Integer) return (Integer) idClaim;
        if (idClaim instanceof Long) return ((Long) idClaim).intValue();
        if (idClaim instanceof String) return Integer.parseInt((String) idClaim);
        return null;
    }
}
