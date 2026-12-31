package com.example.Qatu.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.example.Qatu.dto.LoginRequestDTO;
import com.example.Qatu.dto.LoginResponseDTO;
import com.example.Qatu.exception.InvalidCredentialsException;
import com.example.Qatu.exception.UserDisabledException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenUtil jwtTokenUtil;

    public LoginResponseDTO autenticar(LoginRequestDTO dto) {

        // 1. Autenticar credenciales
        Authentication autenticacion;
        try {
            autenticacion = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(dto.getEmail(), dto.getPassword())
            );
        } catch (DisabledException e) {
            throw new UserDisabledException("Usuario deshabilitado");
        } catch (BadCredentialsException e) {
            throw new InvalidCredentialsException("Credenciales inválidas");
        }

        // 2. Usar la misma cuenta que se acaba de autenticar, sin volver a buscarla
        CustomUserDetails userDetails = (CustomUserDetails) autenticacion.getPrincipal();

        return iniciarSesion(userDetails);
    }

    // Emite el token de una cuenta ya comprobada
    public LoginResponseDTO iniciarSesion(CustomUserDetails userDetails) {
        String token = jwtTokenUtil.generateToken(userDetails, userDetails.getId());

        return LoginResponseDTO.builder()
            .token(token)
            .id(userDetails.getId())
            .nombre(userDetails.getNombre())
            .email(userDetails.getUsername())
            .rol(userDetails.getRol())
            .build();
    }
}