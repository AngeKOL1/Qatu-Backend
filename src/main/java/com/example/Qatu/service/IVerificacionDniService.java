package com.example.Qatu.service;

import com.example.Qatu.dto.EstadoDniDTO;
import com.example.Qatu.dto.VerificacionDniDTO;
import com.example.Qatu.security.CustomUserDetails;

public interface IVerificacionDniService {
    EstadoDniDTO obtenerEstado(CustomUserDetails cuenta);

    // Crea la solicitud en RENIEC y devuelve el enlace que abre Perú Pass
    VerificacionDniDTO iniciar(CustomUserDetails cuenta);

    // Pregunta a RENIEC si ya hay respuesta y marca la cuenta si el DNI coincide
    VerificacionDniDTO consultar(Integer id, CustomUserDetails cuenta);
}
