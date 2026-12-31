package com.example.Qatu.security;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.example.Qatu.exception.UserDisabledException;

import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;

// Única validación del token: la usan las peticiones HTTP y el WebSocket,
// para que ambos apliquen siempre las mismas reglas
@Component
@RequiredArgsConstructor
public class JwtAuthenticator {

    private static final String PREFIJO = "Bearer ";

    private final JwtTokenUtil jwtTokenUtil;
    private final JwtUserDetailsService jwtUserDetailsService;

    // Recibe el valor completo de Authorization ("Bearer <token>").
    // Vacío si el token no es válido; UserDisabledException si la cuenta está bloqueada.
    public Optional<CuentaAutenticada> autenticar(String authorization) {
        if (authorization == null || !authorization.startsWith(PREFIJO)) {
            return Optional.empty();
        }

        String token = authorization.substring(PREFIJO.length());
        Optional<CuentaAutenticada> cuenta;
        try {
            // El email, el rol y el id deben ser de la misma cuenta
            cuenta = jwtUserDetailsService
                    .buscarCuentaDelToken(
                            jwtTokenUtil.getUsernameFromToken(token),
                            jwtTokenUtil.getRolFromToken(token),
                            jwtTokenUtil.getIdUsuarioFromToken(token))
                    .filter(usuario -> jwtTokenUtil.validateToken(token, usuario))
                    .map(usuario -> new CuentaAutenticada(usuario,
                            jwtTokenUtil.getExpirationDateFromToken(token).toInstant()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }

        if (cuenta.isPresent() && !cuenta.get().usuario().isEnabled()) {
            throw new UserDisabledException("Usuario deshabilitado");
        }
        return cuenta;
    }

    // Para conexiones ya abiertas: la cuenta debe seguir existiendo, sin bloqueo
    // y con la misma contraseña
    public boolean sigueHabilitada(CustomUserDetails usuario) {
        return jwtUserDetailsService
                .buscarCuentaDelToken(usuario.getUsername(), usuario.getRol(), usuario.getId())
                .filter(CustomUserDetails::isEnabled)
                .filter(actual -> actual.getHuellaPassword().equals(usuario.getHuellaPassword()))
                .isPresent();
    }
}
