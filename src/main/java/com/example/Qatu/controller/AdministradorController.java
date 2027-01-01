package com.example.Qatu.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.example.Qatu.dto.ActualizarReporteDTO;
import com.example.Qatu.dto.BuscarCuentaDTO;
import com.example.Qatu.dto.CambiarEstadoVendedorDTO;
import com.example.Qatu.dto.CodigoTemporalDTO;
import com.example.Qatu.dto.CuentaRecuperableDTO;
import com.example.Qatu.dto.GenerarCodigoDTO;
import com.example.Qatu.dto.HeatmapResponseDTO;
import com.example.Qatu.dto.PaginaResponseDTO;
import com.example.Qatu.dto.ReporteResponseDTO;
import com.example.Qatu.dto.UltimaUbicacionDTO;
import com.example.Qatu.dto.UmbralRequestDTO;
import com.example.Qatu.dto.VendedorResponseDTO;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.security.CustomUserDetails;
import com.example.Qatu.service.IAdministradorService;
import com.example.Qatu.service.IRecuperacionService;
import com.example.Qatu.service.impl.HeatmapService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdministradorController {

    private final IAdministradorService administradorService;
    private final HeatmapService heatmapService;
    private final IRecuperacionService recuperacionService;

    // ── Vendedores ────────────────────────────────────────────────────────────

    // GET /api/admin/vendedores?estado=PENDIENTE
    @GetMapping("/vendedores")
    public ResponseEntity<PaginaResponseDTO<VendedorResponseDTO>> listarVendedores(
            @RequestParam(required = false) EstadoVendedor estado,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanio) {

        return ResponseEntity.ok(
                administradorService.listarVendedores(estado, pagina, tamanio));
    }

    // GET /api/admin/vendedores/sin-senal — última ubicación de quienes dejaron de enviarla
    @GetMapping("/vendedores/sin-senal")
    public ResponseEntity<PaginaResponseDTO<UltimaUbicacionDTO>> listarSinSenal(
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "100") int tamanio) {

        return ResponseEntity.ok(administradorService.listarSinSenal(pagina, tamanio));
    }

    // PATCH /api/admin/vendedores/{id}/estado
    @PatchMapping("/vendedores/{id}/estado")
    public ResponseEntity<VendedorResponseDTO> cambiarEstado(
            @PathVariable Integer id,
            @Valid @RequestBody CambiarEstadoVendedorDTO dto) {

        return ResponseEntity.ok(
                administradorService.cambiarEstadoVendedor(id, dto.getNuevoEstado()));
    }

    // ── Reportes ──────────────────────────────────────────────────────────────

    // GET /api/admin/reportes?estado=ABIERTO
    @GetMapping("/reportes")
    public ResponseEntity<PaginaResponseDTO<ReporteResponseDTO>> listarReportes(
            @RequestParam(required = false) String estado,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanio) {

        return ResponseEntity.ok(
                administradorService.listarReportes(estado, pagina, tamanio));
    }

    // PATCH /api/admin/reportes/{id}
    @PatchMapping("/reportes/{id}")
    public ResponseEntity<ReporteResponseDTO> actualizarReporte(
            @PathVariable Integer id,
            @Valid @RequestBody ActualizarReporteDTO dto) {

        return ResponseEntity.ok(
                administradorService.actualizarReporte(
                        id, dto.getEstado(), dto.getRespuesta()));
    }

    // ── Recuperación de contraseña ────────────────────────────────────────────
    // Para quien no puede abrir su correo. El administrador comprueba su DNI en persona

    // POST para que el DNI no quede en la URL
    @PostMapping("/recuperacion/buscar")
    public ResponseEntity<List<CuentaRecuperableDTO>> buscarCuenta(
            @Valid @RequestBody BuscarCuentaDTO dto) {

        return ResponseEntity.ok(recuperacionService.buscarPorDni(dto.getDni()));
    }

    @PostMapping("/recuperacion/codigo")
    public ResponseEntity<CodigoTemporalDTO> generarCodigo(
            @Valid @RequestBody GenerarCodigoDTO dto,
            @AuthenticationPrincipal CustomUserDetails admin) {

        return ResponseEntity.ok(recuperacionService.generarCodigo(dto, admin.getId()));
    }

    // PATCH /api/admin/heatmap/umbral
    @PatchMapping("/heatmap/umbral")
    public ResponseEntity<HeatmapResponseDTO> actualizarUmbral(
            @Valid @RequestBody UmbralRequestDTO dto,
            @AuthenticationPrincipal CustomUserDetails admin) {

        return ResponseEntity.ok(heatmapService.actualizarUmbral(dto, admin.getId()));
    }

}