package com.example.Qatu.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.Qatu.dto.EstadoDniDTO;
import com.example.Qatu.dto.VerificacionDniDTO;
import com.example.Qatu.security.CustomUserDetails;
import com.example.Qatu.service.IVerificacionDniService;

import lombok.RequiredArgsConstructor;

// Verificación opcional del DNI de la cuenta con el DNI digital de RENIEC
@RestController
@RequestMapping("/api/verificacion-dni")
@RequiredArgsConstructor
public class VerificacionDniController {

    private final IVerificacionDniService service;

    @GetMapping
    public ResponseEntity<EstadoDniDTO> obtenerEstado(@AuthenticationPrincipal CustomUserDetails cuenta) {
        return ResponseEntity.ok(service.obtenerEstado(cuenta));
    }

    // La app abre "enlace" y después consulta el resultado cada 3 segundos
    @PostMapping
    public ResponseEntity<VerificacionDniDTO> iniciar(@AuthenticationPrincipal CustomUserDetails cuenta) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.iniciar(cuenta));
    }

    @GetMapping("/{id}")
    public ResponseEntity<VerificacionDniDTO> consultar(
            @PathVariable Integer id, @AuthenticationPrincipal CustomUserDetails cuenta) {
        return ResponseEntity.ok(service.consultar(id, cuenta));
    }
}
