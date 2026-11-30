package com.example.Qatu.security;

import com.example.Qatu.exception.UserDisabledException;


import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

//Clase S5
@Component
@RequiredArgsConstructor
public class JwtRequestFilter extends OncePerRequestFilter {

    private final JwtAuthenticator jwtAuthenticator;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        final String header = request.getHeader("Authorization");

        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                jwtAuthenticator.autenticar(header)
                        .map(CuentaAutenticada::usuario)
                        .ifPresent(usuario -> iniciarSesion(usuario, request));
            } catch (UserDisabledException e) {
                // Bloqueado después de iniciar sesión: su token deja de servir
                request.setAttribute("msg", e.getMessage());
            }
        }

        filterChain.doFilter(request, response);
    }

    private void iniciarSesion(CustomUserDetails usuario, HttpServletRequest request) {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(usuario, null, usuario.getAuthorities());
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
