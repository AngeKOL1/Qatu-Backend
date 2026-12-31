package com.example.Qatu.service.impl;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.Qatu.dto.CambiarContrasenaDTO;
import com.example.Qatu.dto.CodigoTemporalDTO;
import com.example.Qatu.dto.CuentaRecuperableDTO;
import com.example.Qatu.dto.GenerarCodigoDTO;
import com.example.Qatu.dto.LoginResponseDTO;
import com.example.Qatu.exception.ForbiddenOperationException;
import com.example.Qatu.exception.ModelNotFoundException;
import com.example.Qatu.exception.ServicioNoDisponibleException;
import com.example.Qatu.mapper.RecuperacionMapper;
import com.example.Qatu.models.Administrador;
import com.example.Qatu.models.CodigoRecuperacion;
import com.example.Qatu.models.enums.RolCuenta;
import com.example.Qatu.repository.AdministradorRepo;
import com.example.Qatu.repository.CodigoRecuperacionRepo;
import com.example.Qatu.repository.UsuarioObservadorRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.security.AuthService;
import com.example.Qatu.security.CustomUserDetails;
import com.example.Qatu.security.JwtUserDetailsService;
import com.example.Qatu.service.IRecuperacionService;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class RecuperacionService implements IRecuperacionService {

    static final Duration VIGENCIA = Duration.ofMinutes(15);
    static final int MAX_INTENTOS = 5;
    // El mismo mensaje para todos los casos: no revela si la cuenta existe
    private static final String CODIGO_NO_VALIDO =
            "El código no es correcto o ya venció. Usa el último que recibiste o pide uno nuevo";

    private final CodigoRecuperacionRepo codigoRepo;
    private final VendedorRepo vendedorRepo;
    private final UsuarioObservadorRepo observadorRepo;
    private final AdministradorRepo administradorRepo;
    private final JwtUserDetailsService cuentas;
    private final RecuperacionMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final CorreoService correoService;
    private final TransactionTemplate transaccion;
    private final TaskExecutor correoExecutor;
    private final SecureRandom azar = new SecureRandom();
    private final String hashDeRelleno;

    public RecuperacionService(CodigoRecuperacionRepo codigoRepo, VendedorRepo vendedorRepo,
            UsuarioObservadorRepo observadorRepo, AdministradorRepo administradorRepo,
            JwtUserDetailsService cuentas, RecuperacionMapper mapper, PasswordEncoder passwordEncoder,
            AuthService authService, CorreoService correoService, TransactionTemplate transaccion,
            @Qualifier("correoExecutor") TaskExecutor correoExecutor) {
        this.codigoRepo = codigoRepo;
        this.vendedorRepo = vendedorRepo;
        this.observadorRepo = observadorRepo;
        this.administradorRepo = administradorRepo;
        this.cuentas = cuentas;
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
        this.correoService = correoService;
        this.transaccion = transaccion;
        this.correoExecutor = correoExecutor;
        this.hashDeRelleno = passwordEncoder.encode("sin-codigo");
    }

    @Override
    public void solicitarCodigo(String email) {
        if (!correoService.estaConfigurado()) {
            log.error("No se pueden enviar códigos: falta QATU_CORREO_USUARIO en el .env");
            throw new ServicioNoDisponibleException(
                    "Ahora no podemos enviar correos. Pide ayuda a un administrador de Qatu");
        }
        // Todo ocurre después de responder: el tiempo de respuesta tampoco revela
        // si la cuenta existe
        enSegundoPlano(() -> cuentas.buscarPorEmail(email.trim())
                .filter(CustomUserDetails::isEnabled)
                .ifPresent(cuenta -> correoService.enviarCodigo(
                        cuenta.getUsername(), cuenta.getNombre(),
                        crearCodigo(cuenta, null).codigo(), VIGENCIA.toMinutes())));
    }

    @Override
    public LoginResponseDTO cambiarContrasena(CambiarContrasenaDTO dto) {
        CustomUserDetails cuenta = cuentas.buscarPorEmail(dto.getEmail().trim())
                .filter(CustomUserDetails::isEnabled)
                .orElse(null);
        Optional<CodigoRecuperacion> ultimo = cuenta == null
                ? Optional.empty()
                : codigoRepo.findFirstByRolAndCuentaIdOrderByIdDesc(rolDe(cuenta), cuenta.getId());

        // El intento se guarda antes de comparar y no se deshace si el código falla
        boolean disponible = ultimo.isPresent()
                && codigoRepo.contarIntento(ultimo.get().getId(), LocalDateTime.now(), MAX_INTENTOS) == 1;
        boolean correcto = passwordEncoder.matches(dto.getCodigo(),
                ultimo.map(CodigoRecuperacion::getCodigoHash).orElse(hashDeRelleno));
        if (!disponible || !correcto) {
            throw new IllegalArgumentException(CODIGO_NO_VALIDO);
        }

        String nueva = passwordEncoder.encode(dto.getPassword());
        LocalDateTime ahora = LocalDateTime.now();
        transaccion.executeWithoutResult(estado -> {
            if (codigoRepo.marcarUsado(ultimo.get().getId(), ahora) == 0) {
                throw new IllegalArgumentException(CODIGO_NO_VALIDO);
            }
            guardarContrasena(cuenta, nueva);
        });
        log.info("Contraseña recuperada: {} {}", cuenta.getRol(), cuenta.getId());

        if (correoService.estaConfigurado()) {
            enSegundoPlano(() -> correoService.avisarCambio(
                    cuenta.getUsername(), cuenta.getNombre(), ahora));
        }
        // Se vuelve a leer: el token depende de la contraseña nueva
        return cuentas.buscarPorId(rolDe(cuenta), cuenta.getId())
                .map(authService::iniciarSesion)
                .orElseThrow(() -> new ModelNotFoundException("Cuenta no encontrada"));
    }

    // ── Administrador ─────────────────────────────────────────────────────────

    @Override
    public List<CuentaRecuperableDTO> buscarPorDni(String dni) {
        return cuentas.buscarPorDni(dni).stream().map(mapper::toCuenta).toList();
    }

    @Override
    public CodigoTemporalDTO generarCodigo(GenerarCodigoDTO dto, Integer adminId) {
        // Los administradores recuperan la suya por correo
        if (dto.getRol() == RolCuenta.ADMIN) {
            throw new ForbiddenOperationException("No se puede generar un código para un administrador");
        }
        CustomUserDetails cuenta = cuentas.buscarPorId(dto.getRol(), dto.getId())
                .orElseThrow(() -> new ModelNotFoundException("Cuenta no encontrada"));
        if (!cuenta.isEnabled()) {
            throw new ForbiddenOperationException("La cuenta está bloqueada");
        }
        Administrador admin = administradorRepo.findById(adminId)
                .orElseThrow(() -> new ModelNotFoundException("Administrador no encontrado"));

        CodigoTemporalDTO codigo = crearCodigo(cuenta, admin);
        log.info("Código de recuperación generado por el administrador {}: {} {}",
                adminId, cuenta.getRol(), cuenta.getId());
        return codigo;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private CodigoTemporalDTO crearCodigo(CustomUserDetails cuenta, Administrador admin) {
        String codigo = String.format("%06d", azar.nextInt(1_000_000));
        LocalDateTime ahora = LocalDateTime.now();
        CodigoRecuperacion guardado = codigoRepo.save(mapper.toEntity(
                cuenta, passwordEncoder.encode(codigo), ahora, ahora.plus(VIGENCIA), admin));
        return new CodigoTemporalDTO(codigo, guardado.getVenceEn());
    }

    private void guardarContrasena(CustomUserDetails cuenta, String hash) {
        switch (rolDe(cuenta)) {
            case VENDEDOR -> vendedorRepo.cambiarPassword(cuenta.getId(), hash);
            case USUARIO_OBSERVADOR -> observadorRepo.cambiarPassword(cuenta.getId(), hash);
            case ADMIN -> administradorRepo.cambiarPassword(cuenta.getId(), hash);
        }
    }

    private RolCuenta rolDe(CustomUserDetails cuenta) {
        return RolCuenta.valueOf(cuenta.getRol());
    }

    private void enSegundoPlano(Runnable tarea) {
        try {
            correoExecutor.execute(() -> {
                try {
                    tarea.run();
                } catch (RuntimeException e) {
                    log.error("No se pudo enviar un correo de recuperación", e);
                }
            });
        } catch (TaskRejectedException e) {
            log.error("Demasiados correos en espera: se descartó uno");
        }
    }
}
