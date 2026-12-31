package com.example.Qatu.security;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;

@Getter
public class CustomUserDetails extends User {

    private final Integer id;
    private final String nombre;
    private final String rol; // VENDEDOR | USUARIO_OBSERVADOR | ADMIN

    // Va en el token: al cambiar la contraseña, las sesiones anteriores dejan de servir.
    // Se calcula aquí porque Spring borra la contraseña después del login.
    private final String huellaPassword;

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
        this.huellaPassword = calcularHuella(password);
    }

    // Resumen del hash guardado: no permite recuperar la contraseña ni su hash
    private static String calcularHuella(String passwordHash) {
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256")
                    .digest(passwordHash.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(resumen, 16));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // El admin y el propio vendedor ven todos los datos de ese vendedor.
    // Se comprueba también el rol: un observador puede tener el mismo id.
    public boolean tieneAccesoCompletoA(Integer vendedorId) {
        return "ADMIN".equals(rol)
                || ("VENDEDOR".equals(rol) && id.equals(vendedorId));
    }
}
