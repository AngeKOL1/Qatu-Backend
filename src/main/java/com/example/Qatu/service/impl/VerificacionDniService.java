package com.example.Qatu.service.impl;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.Qatu.config.DniDigitalConfig;
import com.example.Qatu.dto.EstadoDniDTO;
import com.example.Qatu.dto.VerificacionDniDTO;
import com.example.Qatu.exception.ModelNotFoundException;
import com.example.Qatu.exception.ServicioNoDisponibleException;
import com.example.Qatu.mapper.VerificacionDniMapper;
import com.example.Qatu.models.VerificacionDni;
import com.example.Qatu.models.enums.EstadoVerificacionDni;
import com.example.Qatu.models.enums.RolCuenta;
import com.example.Qatu.repository.UsuarioObservadorRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.VerificacionDniRepo;
import com.example.Qatu.security.CustomUserDetails;
import com.example.Qatu.security.LimitadorIntentos;
import com.example.Qatu.service.IVerificacionDniService;
import com.example.Qatu.service.dni.DniConfirmado;
import com.example.Qatu.service.dni.LectorDniDigital;
import com.example.Qatu.service.dni.ReniecDniCliente;
import com.example.Qatu.service.dni.RespuestaDni;
import com.example.Qatu.service.dni.SolicitudDni;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class VerificacionDniService implements IVerificacionDniService {

    private static final String DATOS_PEDIDOS = "CUI_DNI";

    private final DniDigitalConfig config;
    private final ReniecDniCliente reniec;
    private final LectorDniDigital lector;
    private final VerificacionDniRepo repo;
    private final VendedorRepo vendedorRepo;
    private final UsuarioObservadorRepo observadorRepo;
    private final VerificacionDniMapper mapper;
    private final LimitadorIntentos limitador;
    private final TransactionTemplate transaccion;
    private final SecureRandom azar = new SecureRandom();

    @Override
    public EstadoDniDTO obtenerEstado(CustomUserDetails cuenta) {
        LocalDateTime verificadoEn = verificadoEn(cuenta);
        return new EstadoDniDTO(config.estaConfigurado(), verificadoEn != null, verificadoEn);
    }

    @Override
    public VerificacionDniDTO iniciar(CustomUserDetails cuenta) {
        if (!config.estaConfigurado()) {
            throw new ServicioNoDisponibleException(
                    "La verificación con DNI digital no está disponible. Un administrador puede revisar tu DNI");
        }
        if (verificadoEn(cuenta) != null) {
            throw new IllegalArgumentException("Tu DNI ya está verificado");
        }
        limitador.iniciarVerificacionDni(cuenta.getRol(), cuenta.getId());

        String nonce = crearNonce();
        SolicitudDni solicitud = reniec.iniciar(nonce);
        VerificacionDni verificacion = repo.save(mapper.toEntity(
                rolDe(cuenta), cuenta.getId(), solicitud.transaccionId(), nonce, DATOS_PEDIDOS,
                LocalDateTime.now(), LocalDateTime.ofInstant(solicitud.vence(), ZoneId.systemDefault())));
        return mapper.toDTO(verificacion, verificacion.getEstado(), solicitud.enlace());
    }

    @Override
    public VerificacionDniDTO consultar(Integer id, CustomUserDetails cuenta) {
        VerificacionDni verificacion = buscar(id, cuenta);
        if (verificacion.getEstado() != EstadoVerificacionDni.PENDIENTE) {
            return mapper.toDTO(verificacion, verificacion.getEstado(), null);
        }

        RespuestaDni respuesta = reniec.consultar(verificacion.getTransaccionId());
        EstadoVerificacionDni estado = switch (respuesta.estado()) {
            // Se mira el plazo después de preguntar: la respuesta pudo llegar justo al final
            case EN_ESPERA -> LocalDateTime.now().isAfter(verificacion.getVenceEn())
                    ? resolver(verificacion, EstadoVerificacionDni.VENCIDA)
                    : EstadoVerificacionDni.PENDIENTE;
            case RECHAZADA -> resolver(verificacion, EstadoVerificacionDni.RECHAZADA);
            case NO_VALIDA -> resolver(verificacion, EstadoVerificacionDni.NO_VALIDA);
            case RECIBIDA -> comparar(verificacion, respuesta.credencial(), cuenta);
        };
        return mapper.toDTO(verificacion, estado, null);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private EstadoVerificacionDni comparar(
            VerificacionDni verificacion, String credencial, CustomUserDetails cuenta) {
        Optional<DniConfirmado> confirmado = lector.leer(credencial, verificacion.getNonce());
        if (confirmado.isEmpty()) {
            return resolver(verificacion, EstadoVerificacionDni.NO_VALIDA);
        }
        LocalDateTime ahora = LocalDateTime.now();
        String dni = confirmado.get().dni();
        return transaccion.execute(tx -> {
            // La base compara el DNI: si no es el de la cuenta, no marca nada
            int marcadas = rolDe(cuenta) == RolCuenta.VENDEDOR
                    ? vendedorRepo.marcarDniVerificado(cuenta.getId(), dni, ahora)
                    : observadorRepo.marcarDniVerificado(cuenta.getId(), dni, ahora);
            EstadoVerificacionDni estado = marcadas == 1
                    ? EstadoVerificacionDni.VERIFICADA
                    : EstadoVerificacionDni.NO_COINCIDE;
            repo.resolver(verificacion.getId(), estado, ahora, confirmado.get().firma());
            log.info("Verificación de DNI {}: {}", verificacion.getId(), estado);
            return estado;
        });
    }

    private EstadoVerificacionDni resolver(VerificacionDni verificacion, EstadoVerificacionDni estado) {
        repo.resolver(verificacion.getId(), estado, LocalDateTime.now(), null);
        log.info("Verificación de DNI {}: {}", verificacion.getId(), estado);
        return estado;
    }

    private VerificacionDni buscar(Integer id, CustomUserDetails cuenta) {
        return repo.findByIdAndRolAndCuentaId(id, rolDe(cuenta), cuenta.getId())
                .orElseThrow(() -> new ModelNotFoundException("Verificación no encontrada"));
    }

    // null si todavía no está verificado
    private LocalDateTime verificadoEn(CustomUserDetails cuenta) {
        if (rolDe(cuenta) == RolCuenta.VENDEDOR) {
            return vendedorRepo.findById(cuenta.getId())
                    .orElseThrow(() -> new ModelNotFoundException("Cuenta no encontrada"))
                    .getDniVerificadoEn();
        }
        return observadorRepo.findById(cuenta.getId())
                .orElseThrow(() -> new ModelNotFoundException("Cuenta no encontrada"))
                .getDniVerificadoEn();
    }

    private RolCuenta rolDe(CustomUserDetails cuenta) {
        return RolCuenta.valueOf(cuenta.getRol());
    }

    private String crearNonce() {
        byte[] bytes = new byte[32];
        azar.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
