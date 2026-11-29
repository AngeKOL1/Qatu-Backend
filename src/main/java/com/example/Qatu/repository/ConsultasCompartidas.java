package com.example.Qatu.repository;

// Fragmentos que usan varios repositorios, para que todos apliquen la misma regla
final class ConsultasCompartidas {

    private ConsultasCompartidas() {
    }

    // El login busca en las tres tablas, así que el email debe ser único entre todas,
    // sin distinguir mayúsculas
    static final String EMAIL_EN_USO = """
            SELECT EXISTS (SELECT 1 FROM vendedores WHERE LOWER(email) = LOWER(:email))
                OR EXISTS (SELECT 1 FROM usuarios_observadores WHERE LOWER(email) = LOWER(:email))
                OR EXISTS (SELECT 1 FROM administradores WHERE LOWER(email) = LOWER(:email))
            """;

    // Una fila por vendedor activo y visible: su ubicación activa más reciente.
    // Los ocultos y suspendidos no cuentan para la congestión ni los cupos.
    static final String UBICACIONES_VIGENTES = """
            WITH vigentes AS (
                SELECT u.vendedor_id, u.coordenada
                FROM ubicaciones u
                JOIN vendedores v ON v.id = u.vendedor_id
                WHERE u.activo = true
                  AND v.estado = 'ACTIVO'
                  AND v.visible = true
                  AND NOT EXISTS (
                      SELECT 1 FROM ubicaciones r
                      WHERE r.vendedor_id = u.vendedor_id
                        AND r.activo = true
                        AND (r.timestamp > u.timestamp
                             OR (r.timestamp = u.timestamp AND r.id > u.id))
                  )
            )
            """;
}
