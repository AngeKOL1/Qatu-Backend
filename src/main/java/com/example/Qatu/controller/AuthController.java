package com.example.Qatu.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.example.Qatu.dto.CambiarContrasenaDTO;
import com.example.Qatu.dto.LoginRequestDTO;
import com.example.Qatu.dto.LoginResponseDTO;
import com.example.Qatu.dto.MensajeDTO;
import com.example.Qatu.dto.SolicitarCodigoDTO;
import com.example.Qatu.dto.UsuarioObservadorRegisterDTO;
import com.example.Qatu.dto.UsuarioObservadorResponseDTO;
import com.example.Qatu.dto.VendedorRegisterDTO;
import com.example.Qatu.dto.VendedorResponseDTO;
import com.example.Qatu.exception.InvalidCredentialsException;
import com.example.Qatu.exception.UserDisabledException;
import com.example.Qatu.mapper.VendedorMapper;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.security.AuthService;
import com.example.Qatu.security.LimitadorIntentos;
import com.example.Qatu.service.IRecuperacionService;
import com.example.Qatu.service.IUsuarioObservadorService;
import com.example.Qatu.service.IVendedorService;

import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final LimitadorIntentos limitador;
    private final IVendedorService vendedorService;
    private final VendedorMapper vendedorMapper;
    private final IUsuarioObservadorService usuarioObservadorService;
    private final IRecuperacionService recuperacionService;

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(
            @Valid @RequestBody LoginRequestDTO dto, HttpServletRequest request) {

        String ip = request.getRemoteAddr();
        limitador.iniciarLogin(ip, dto.getEmail());
        try {
            LoginResponseDTO response = authService.autenticar(dto);
            limitador.loginCorrecto(ip, dto.getEmail());
            return ResponseEntity.ok(response);
        } catch (InvalidCredentialsException | UserDisabledException e) {
            throw e;
        } catch (RuntimeException e) {
            limitador.descartarLogin(ip, dto.getEmail());
            throw e;
        }
    }

    @PostMapping("/register/vendedor")
    public ResponseEntity<VendedorResponseDTO> registrarVendedor(
            @Valid @RequestBody VendedorRegisterDTO dto, HttpServletRequest request) {

        limitador.iniciarRegistro(request.getRemoteAddr());
        Vendedor vendedor = vendedorService.registrarVendedor(dto);
        VendedorResponseDTO response = vendedorMapper.toResponseDTO(vendedor);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/register/observador")
    public ResponseEntity<UsuarioObservadorResponseDTO> registrarUsuarioObservador(
            @Valid @RequestBody UsuarioObservadorRegisterDTO dto, HttpServletRequest request) {

        limitador.iniciarRegistro(request.getRemoteAddr());
        UsuarioObservadorResponseDTO response = usuarioObservadorService.registrarUsuarioObservador(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ── Recuperar la contraseña ───────────────────────────────────────────────

    // Responde lo mismo exista o no la cuenta
    @PostMapping("/recuperacion/codigo")
    public ResponseEntity<MensajeDTO> solicitarCodigo(
            @Valid @RequestBody SolicitarCodigoDTO dto, HttpServletRequest request) {

        limitador.iniciarRecuperacion(request.getRemoteAddr(), dto.getEmail());
        recuperacionService.solicitarCodigo(dto.getEmail());
        return ResponseEntity.accepted().body(new MensajeDTO(
                "Si el correo está registrado, recibirás un código en unos minutos"));
    }

    @PostMapping("/recuperacion/contrasena")
    public ResponseEntity<LoginResponseDTO> cambiarContrasena(
            @Valid @RequestBody CambiarContrasenaDTO dto, HttpServletRequest request) {

        String ip = request.getRemoteAddr();
        limitador.iniciarCodigo(ip);
        LoginResponseDTO response = recuperacionService.cambiarContrasena(dto);
        limitador.codigoCorrecto(ip);
        return ResponseEntity.ok(response);
    }
}
