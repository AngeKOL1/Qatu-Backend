package com.example.Qatu.security;

import io.jsonwebtoken.JwtException;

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

    private final JwtTokenUtil jwtTokenUtil;
    private final JwtUserDetailsService jwtUserDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        final String header = request.getHeader("Authorization");
        CustomUserDetails usuario = null;
        String jwtToken = null;

        if (header != null && header.startsWith("Bearer ")) {
            jwtToken = header.substring(7);
            try {
                String correo = jwtTokenUtil.getUsernameFromToken(jwtToken);
                String rol = jwtTokenUtil.getRolFromToken(jwtToken);

                // 👇 Guardar el idUsuario directamente en la request
                Integer idUsuario = jwtTokenUtil.getIdUsuarioFromToken(jwtToken);
                if (idUsuario != null) {
                    request.setAttribute("authenticatedUserId", idUsuario);
                }

                // El email, el rol y el id deben ser de la misma cuenta
                usuario = jwtUserDetailsService
                        .buscarCuentaDelToken(correo, rol, idUsuario)
                        .orElse(null);

            } catch (JwtException | IllegalArgumentException e) {
                request.setAttribute("jwtError", e.getMessage());
            }
        }

        if (usuario != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            boolean tokenValido = jwtTokenUtil.validateToken(jwtToken, usuario);

            if (tokenValido && !usuario.isEnabled()) {
                // Bloqueado después de iniciar sesión: su token deja de servir
                request.setAttribute("msg", "Usuario deshabilitado");
            } else if (tokenValido) {
                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(usuario, null, usuario.getAuthorities());
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }

        filterChain.doFilter(request, response);
    }
}