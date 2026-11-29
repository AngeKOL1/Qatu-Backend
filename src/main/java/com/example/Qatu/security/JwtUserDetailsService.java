package com.example.Qatu.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.example.Qatu.models.enums.EstadoObservador;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.UsuarioObservadorRepo;
import com.example.Qatu.repository.AdministradorRepo;
import com.example.Qatu.repository.projection.CuentaProjection;

import java.util.List;
import java.util.Optional;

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

    // ── Búsqueda por tabla ────────────────────────────────────────────────────

    private Optional<CustomUserDetails> buscarVendedor(String email) {
        return vendedorRepo.findCuentaByEmail(email)
                .map(c -> crear(c, "VENDEDOR", true));
    }

    private Optional<CustomUserDetails> buscarObservador(String email) {
        return observadorRepo.findCuentaByEmail(email)
                .map(c -> crear(c, "USUARIO_OBSERVADOR",
                        c.getEstado() != EstadoObservador.BLOQUEADO));
    }

    private Optional<CustomUserDetails> buscarAdministrador(String email) {
        return adminRepo.findCuentaByEmail(email)
                .map(c -> crear(c, "ADMIN", true));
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
