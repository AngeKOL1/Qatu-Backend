package com.example.Qatu.security;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;
import java.util.Collection;

@Getter
public class CustomUserDetails extends User {

    private final Integer id;
    private final String nombre;
    private final String rol; // VENDEDOR | USUARIO_OBSERVADOR | ADMIN

    public CustomUserDetails(Integer id, String username, String password,
                             String nombre, String rol,
                             Collection<? extends GrantedAuthority> authorities) {
        this(id, username, password, nombre, rol, true, authorities);
    }

    // habilitado = false impide iniciar sesión y usar tokens ya emitidos
    public CustomUserDetails(Integer id, String username, String password,
                             String nombre, String rol, boolean habilitado,
                             Collection<? extends GrantedAuthority> authorities) {
        super(username, password, habilitado, true, true, true, authorities);
        this.id = id;
        this.nombre = nombre;
        this.rol = rol;
    }

    // El admin y el propio vendedor ven todos los datos de ese vendedor.
    // Se comprueba también el rol: un observador puede tener el mismo id.
    public boolean tieneAccesoCompletoA(Integer vendedorId) {
        return "ADMIN".equals(rol)
                || ("VENDEDOR".equals(rol) && id.equals(vendedorId));
    }
}
