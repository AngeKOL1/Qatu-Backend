package com.example.Qatu.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.Qatu.dto.EstadoActividadDTO;
import com.example.Qatu.dto.FcmTokenRequestDTO;
import com.example.Qatu.dto.VendedorPerfilDTO;
import com.example.Qatu.dto.VendedorResponseDTO;
import com.example.Qatu.mapper.VendedorMapper;
import com.example.Qatu.security.CustomUserDetails;
import com.example.Qatu.security.JwtTokenUtil;
import com.example.Qatu.service.IVendedorService;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;

// VendedorController.java
@RestController
@RequestMapping("/api/vendedores")
@AllArgsConstructor
public class VendedorController {

    private final IVendedorService vendedorService;
    private final VendedorMapper mapper;
    private final JwtTokenUtil jwtTokenUtil;

    @GetMapping
    public ResponseEntity<List<VendedorResponseDTO>> listar() {
        List<VendedorResponseDTO> vendedores = vendedorService.findAll()
                .stream()
                .map(mapper::toResponseDTO)
                .toList();
        return ResponseEntity.ok(vendedores);
    }

    // GET /api/vendedores/{id}
    @GetMapping("/{id}")
    public ResponseEntity<?> obtener(
            @PathVariable Integer id,
            @AuthenticationPrincipal CustomUserDetails usuario) {
        // El admin y el propio vendedor ven todo; los demás, solo los datos públicos
        if (tieneAccesoCompleto(id, usuario)) {
            return ResponseEntity.ok(mapper.toResponseDTO(vendedorService.findById(id)));
        }
        return ResponseEntity.ok(vendedorService.obtenerPublico(id));
    }

    @PatchMapping("/mi-estado")
    public ResponseEntity<VendedorResponseDTO> cambiarEstadoActividad(
            @Valid @RequestBody EstadoActividadDTO dto,
            @RequestHeader("Authorization") String token) {

        Integer vendedorId = jwtTokenUtil.getIdUsuarioFromToken(token);
        VendedorResponseDTO response = vendedorService.cambiarVisibilidad(vendedorId, dto.getVisible());

        return ResponseEntity.ok(response);
    }

    // En VendedorController:
    @PatchMapping("/mi-fcm-token")
    public ResponseEntity<Void> actualizarFcmToken(
            @Valid @RequestBody FcmTokenRequestDTO dto,
            @RequestHeader("Authorization") String token) {

        Integer vendedorId = jwtTokenUtil.getIdUsuarioFromToken(token);
        vendedorService.actualizarFcmToken(vendedorId, dto.getFcmToken());
        return ResponseEntity.ok().build();
    }

    // GET /api/vendedores/{id}/perfil
    @GetMapping("/{id}/perfil")
    public ResponseEntity<VendedorPerfilDTO> obtenerPerfil(
            @PathVariable Integer id,
            @AuthenticationPrincipal CustomUserDetails usuario) {
        return ResponseEntity.ok(
                vendedorService.obtenerPerfil(id, tieneAccesoCompleto(id, usuario)));
    }

    // Se comprueba también el rol: un observador puede tener el mismo id que un vendedor
    private boolean tieneAccesoCompleto(Integer vendedorId, CustomUserDetails usuario) {
        if (usuario == null) {
            return false;
        }
        return "ADMIN".equals(usuario.getRol())
                || ("VENDEDOR".equals(usuario.getRol()) && vendedorId.equals(usuario.getId()));
    }
}
