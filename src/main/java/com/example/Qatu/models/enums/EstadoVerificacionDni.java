package com.example.Qatu.models.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EstadoVerificacionDni {
    PENDIENTE("Abre Perú Pass y comparte tu número de DNI"),
    VERIFICADA("RENIEC confirmó tu DNI"),
    NO_COINCIDE("El DNI digital que compartiste no es el de tu cuenta"),
    RECHAZADA("No se compartió el DNI en Perú Pass. Puedes intentarlo de nuevo"),
    NO_VALIDA("RENIEC no pudo validar ese DNI digital. Revisa que esté vigente en Perú Pass"),
    VENCIDA("Se acabó el tiempo. Inicia una verificación nueva");

    private final String mensaje;
}
