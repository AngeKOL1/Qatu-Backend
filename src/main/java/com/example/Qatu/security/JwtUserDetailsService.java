package com.example.Qatu.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.example.Qatu.models.enums.EstadoObservador;
import com.example.Qatu.models.enums.RolCuenta;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.UsuarioObservadorRepo;
import com.example.Qatu.repository.AdministradorRepo;
import com.example.Qatu.repository.projection.CuentaObservadorProjection;
import com.example.Qatu.repository.projection.CuentaProjection;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class JwtUserDetailsService implements UserDetailsService {

    private final VendedorRepo vendedorRepo;
    private final UsuarioObservadorRepo observadorRepo;
    private final AdministradorRepo adminRepo;

    // Para el login: todavía no se conoce el rol
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return buscarVendedor(email)
                .or(() -> buscarObservador(email))
                .or(() -> buscarAdministrador(email))
                .orElseThrow(() ->
                        new UsernameNotFoundException("Usuario no encontrado: " + email));
    }

    // Para cada petición: busca solo en la tabla del rol del token
    // y exige que el id sea el de esa misma cuenta
    public Optional<CustomUserDetails> buscarCuentaDelToken(
            String email, String rol, Integer id) {

        if (email == null || rol == null || id == null) {
            return Optional.empty();
        }

        Optional<CustomUserDetails> cuenta = switch (rol) {
            case "VENDEDOR" -> buscarVendedor(email);
            case "USUARIO_OBSERVADOR" -> buscarObservador(email);
            case "ADMIN" -> buscarAdministrador(email);
            default -> Optional.empty();
        };

        return cuenta.filter(c -> id.equals(c.getId()));
    }

    // ── Recuperación de contraseña ────────────────────────────────────────────

    // Sin distinguir mayúsculas, igual que al registrarse
    public Optional<CustomUserDetails> buscarPorEmail(String email) {
        return vendedorRepo.findFirstCuentaByEmailIgnoreCaseOrderById(email).map(this::deVendedor)
                .or(() -> observadorRepo.findFirstCuentaByEmailIgnoreCaseOrderById(email).map(this::deObservador))
                .or(() -> adminRepo.findFirstCuentaByEmailIgnoreCaseOrderById(email).map(this::deAdministrador));
    }

    public Optional<CustomUserDetails> buscarPorId(RolCuenta rol, Integer id) {
        return switch (rol) {
            case VENDEDOR -> vendedorRepo.findCuentaById(id).map(this::deVendedor);
            case USUARIO_OBSERVADOR -> observadorRepo.findCuentaById(id).map(this::deObservador);
            case ADMIN -> adminRepo.findCuentaById(id).map(this::deAdministrador);
        };
    }

    // Una persona puede tener una cuenta de vendedor y otra de observador
    public List<CustomUserDetails> buscarPorDni(String dni) {
        return Stream.concat(
                vendedorRepo.findCuentaByDni(dni).map(this::deVendedor).stream(),
                observadorRepo.findCuentaByDni(dni).map(this::deObservador).stream())
                .toList();
    }

    // ── Búsqueda por tabla ────────────────────────────────────────────────────

    private Optional<CustomUserDetails> buscarVendedor(String email) {
        return vendedorRepo.findCuentaByEmail(email).map(this::deVendedor);
    }

    private Optional<CustomUserDetails> buscarObservador(String email) {
        return observadorRepo.findCuentaByEmail(email).map(this::deObservador);
    }

    private Optional<CustomUserDetails> buscarAdministrador(String email) {
        return adminRepo.findCuentaByEmail(email).map(this::deAdministrador);
    }

    private CustomUserDetails deVendedor(CuentaProjection cuenta) {
        return crear(cuenta, "VENDEDOR", true);
    }

    private CustomUserDetails deObservador(CuentaObservadorProjection cuenta) {
        return crear(cuenta, "USUARIO_OBSERVADOR", cuenta.getEstado() != EstadoObservador.BLOQUEADO);
    }

    private CustomUserDetails deAdministrador(CuentaProjection cuenta) {
        return crear(cuenta, "ADMIN", true);
    }

    private CustomUserDetails crear(CuentaProjection cuenta, String rol, boolean habilitado) {
        return new CustomUserDetails(
                cuenta.getId(),
                cuenta.getEmail(),
                cuenta.getPassword(),
                cuenta.getNombre(),
                rol,
                habilitado,
                List.of(new SimpleGrantedAuthority(rol)));
    }
}
