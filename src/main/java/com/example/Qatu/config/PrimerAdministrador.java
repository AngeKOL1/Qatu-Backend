package com.example.Qatu.config;

import com.example.Qatu.mapper.AdministradorMapper;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.Qatu.repository.AdministradorRepo;

/**
 * Crea el primer administrador con los datos del .env, solo si la base no tiene ninguno.
 */
@Component
public class PrimerAdministrador implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PrimerAdministrador.class);

    private final AdministradorRepo repo;
    private final PasswordEncoder passwordEncoder;
    private final AdministradorMapper mapper;
    private final String email;
    private final String password;

    public PrimerAdministrador(AdministradorRepo repo, PasswordEncoder passwordEncoder,
            AdministradorMapper mapper,
            @Value("${qatu.admin.email:}") String email,
            @Value("${qatu.admin.password:}") String password) {
        this.repo = repo;
        this.passwordEncoder = passwordEncoder;
        this.mapper = mapper;
        this.email = email.trim();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if ((email.isEmpty() && password.isEmpty()) || repo.count() > 0) {
            return;
        }
        // Mismos límites que el registro: BCrypt solo admite 72 bytes
        if (!email.contains("@") || password.length() < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Para crear el primer administrador, QATU_ADMIN_EMAIL debe ser "
                    + "un correo y QATU_ADMIN_PASSWORD debe tener entre 8 caracteres y 72 bytes");
        }
        repo.save(mapper.toEntity("Administrador Qatu", email, passwordEncoder.encode(password)));
        log.info("Se creó el primer administrador");
    }
}
