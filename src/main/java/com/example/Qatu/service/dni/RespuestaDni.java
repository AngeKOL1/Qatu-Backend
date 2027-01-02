package com.example.Qatu.service.dni;

// credencial: el DNI digital tal como lo envió el teléfono (SD-JWT). Solo llega en RECIBIDA
public record RespuestaDni(Estado estado, String credencial) {

    public enum Estado { EN_ESPERA, RECIBIDA, RECHAZADA, NO_VALIDA }

    static RespuestaDni sin(Estado estado) {
        return new RespuestaDni(estado, null);
    }

    // No se incluye la credencial: tiene datos personales
    @Override
    public String toString() {
        return "RespuestaDni[" + estado + "]";
    }
}
