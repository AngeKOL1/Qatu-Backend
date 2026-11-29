package com.example.Qatu.security;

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

import com.example.Qatu.dto.LoginRequestDTO;
import com.example.Qatu.exception.InvalidCredentialsException;
import com.example.Qatu.exception.UserDisabledException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtTokenUtil jwtTokenUtil;
    @Mock private JwtUserDetailsService jwtUserDetailsService;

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
}
