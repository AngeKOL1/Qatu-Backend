package com.example.Qatu.security;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.example.Qatu.dto.LoginRequestDTO;
import com.example.Qatu.dto.LoginResponseDTO;
import com.example.Qatu.exception.InvalidCredentialsException;
import com.example.Qatu.exception.UserDisabledException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtTokenUtil jwtTokenUtil;

    @InjectMocks private AuthService authService;

    @Test
    @DisplayName("Una contraseña incorrecta lanza InvalidCredentialsException")
    void credencialesInvalidas() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("x"));
        assertThrows(InvalidCredentialsException.class,
                () -> authService.autenticar(new LoginRequestDTO()));
    }

    @Test
    @DisplayName("Un usuario deshabilitado lanza UserDisabledException")
    void usuarioDeshabilitado() {
        when(authenticationManager.authenticate(any())).thenThrow(new DisabledException("x"));
        assertThrows(UserDisabledException.class,
                () -> authService.autenticar(new LoginRequestDTO()));
    }

    @Test
    @DisplayName("El token se emite para la misma cuenta que se autenticó")
    void mismaCuentaAutenticada() {
        CustomUserDetails cuenta = new CustomUserDetails(7, "a@b.com", "x", "Ana", "ADMIN",
                List.of(new SimpleGrantedAuthority("ADMIN")));
        when(authenticationManager.authenticate(any())).thenReturn(
                new UsernamePasswordAuthenticationToken(cuenta, null, cuenta.getAuthorities()));
        when(jwtTokenUtil.generateToken(cuenta, 7)).thenReturn("token");

        LoginResponseDTO respuesta = authService.autenticar(new LoginRequestDTO());

        assertEquals("token", respuesta.getToken());
        assertEquals(7, respuesta.getId());
        assertEquals("ADMIN", respuesta.getRol());
    }
}
