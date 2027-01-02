package com.example.Qatu.service.dni;

// firma: prueba que firmó el teléfono (Key Binding JWT). No tiene datos personales
public record DniConfirmado(String dni, String firma) {

    @Override
    public String toString() {
        return "DniConfirmado[***]";
    }
}
