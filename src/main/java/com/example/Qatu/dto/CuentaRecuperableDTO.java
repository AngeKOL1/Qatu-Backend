package com.example.Qatu.dto;

import com.example.Qatu.models.enums.RolCuenta;

// Lo que ve el administrador para confirmar la identidad de la persona
public record CuentaRecuperableDTO(RolCuenta rol, Integer id, String nombre, String email) {
}
