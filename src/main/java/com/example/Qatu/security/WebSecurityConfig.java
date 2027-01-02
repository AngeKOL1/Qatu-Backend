package com.example.Qatu.security;

import com.example.Qatu.config.CorsConfig;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class WebSecurityConfig {

    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;
    private final UserDetailsService jwtUserDetailsService;
    private final JwtRequestFilter jwtRequestFilter;
    private final CorsConfig corsConfig;

    // Roles
    public static final String ADMIN = "ADMIN";
    public static final String VENDEDOR = "VENDEDOR";
    public static final String USUARIO_OBSERVADOR = "USUARIO_OBSERVADOR";

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public static PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Autowired
    public void configureGlobal(AuthenticationManagerBuilder auth) throws Exception {
        auth.userDetailsService(jwtUserDetailsService)
            .passwordEncoder(passwordEncoder());
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        config.setAllowedOrigins(corsConfig.getOrigenes());
        config.setAllowedHeaders(List.of("*"));
        config.setAllowedMethods(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public CorsFilter corsFilter() {
        return new CorsFilter(corsConfigurationSource());
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(sm ->
                sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(req -> req

                // ── Públicas — registro y login ──────────────────────────
                // El navegador no puede enviar Authorization al abrir el WebSocket:
                // el token se exige en el CONNECT (StompSeguridadInterceptor)
                .requestMatchers("/ws/mapa/**").permitAll()
                .requestMatchers("/ws/mapa-native/**").permitAll()

                .requestMatchers(HttpMethod.POST, "/api/auth/register/vendedor").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/register/observador").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/recuperacion/codigo").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/recuperacion/contrasena").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/categorias").permitAll()

                // Productos de vendedores
                .requestMatchers(HttpMethod.GET, "/api/productos/{id}/productos").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/productos/mis-productos").hasAuthority("VENDEDOR")
                .requestMatchers(HttpMethod.PUT, "/api/productos/mis-productos/{pid}").hasAuthority("VENDEDOR")
                .requestMatchers(HttpMethod.DELETE, "/api/productos/mis-productos/{pid}").hasAuthority("VENDEDOR")

                // Zonas del mapa
                .requestMatchers(HttpMethod.GET, "/api/zonas/mapa").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/zonas/admin/zonas").hasAuthority("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/zonas/admin/{id}").hasAuthority("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/zonas/admin/{id}").hasAuthority("ADMIN")

                // Sugerencias de reasignación
                .requestMatchers("/api/sugerencias/**").hasAuthority("VENDEDOR")


                
                // El listado incluye email y teléfono
                .requestMatchers("/api/vendedores").hasAuthority("ADMIN")
                .requestMatchers("/api/vendedores/mi-**").hasAuthority("VENDEDOR")
                .requestMatchers("/api/vendedores/{id}/perfil").authenticated()

                // Administración de vendedores y reportes solo para ADMIN
                .requestMatchers("/api/admin/**").hasAuthority("ADMIN")

                // Para Mapa
                .requestMatchers("/api/mapa/heatmap").authenticated()
                .requestMatchers("/api/mapa/vendedores").authenticated()

                // Reportes
                .requestMatchers("/api/reportes/mis-reportes").hasAuthority("VENDEDOR")

                //Observadores
                .requestMatchers("/api/observadores/mi-perfil").hasAuthority("USUARIO_OBSERVADOR")

                // Verificación opcional del DNI con RENIEC
                .requestMatchers("/api/verificacion-dni/**").hasAnyAuthority("VENDEDOR", "USUARIO_OBSERVADOR")

                // ── Todo lo demás requiere autenticación ─────────────────
                .anyRequest().authenticated()
            )
            .exceptionHandling(e ->
                e.authenticationEntryPoint(jwtAuthenticationEntryPoint)
                 .accessDeniedHandler(jwtAccessDeniedHandler));

        http.addFilterBefore(jwtRequestFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}