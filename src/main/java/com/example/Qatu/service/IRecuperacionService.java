package com.example.Qatu.service;

import java.util.List;

import com.example.Qatu.dto.CambiarContrasenaDTO;
import com.example.Qatu.dto.CodigoTemporalDTO;
import com.example.Qatu.dto.CuentaRecuperableDTO;
import com.example.Qatu.dto.GenerarCodigoDTO;
import com.example.Qatu.dto.LoginResponseDTO;

public interface IRecuperacionService {
    // Envía un código al correo, si la cuenta existe. No informa si existe
    void solicitarCodigo(String email);

    // Cambia la contraseña y devuelve una sesión ya iniciada
    LoginResponseDTO cambiarContrasena(CambiarContrasenaDTO dto);

    // ── Administrador ─────────────────────────────────────────────────────────

    List<CuentaRecuperableDTO> buscarPorDni(String dni);

    CodigoTemporalDTO generarCodigo(GenerarCodigoDTO dto, Integer adminId);
}
