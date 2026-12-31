package com.example.Qatu.mapper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.example.Qatu.dto.ProductoUpdateDTO;
import com.example.Qatu.dto.ZonaRequestDTO;
import com.example.Qatu.models.Administrador;
import com.example.Qatu.models.Producto;
import com.example.Qatu.models.Reporte;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.Zona;
import com.example.Qatu.models.enums.TipoZona;
import com.example.Qatu.util.GeoUtils;

// Casos en los que un mapper mal configurado pasaría desapercibido
class MappersTest {

    @Test
    @DisplayName("Cerrar sesión borra el token de avisos")
    void fcmTokenNulo() {
        Vendedor vendedor = new Vendedor();
        vendedor.setFcmToken("token");
        Mappers.getMapper(VendedorMapper.class).cambiarFcmToken(vendedor, null);
        assertNull(vendedor.getFcmToken());
    }

    @Test
    @DisplayName("Un reporte conserva su respuesta si no llega una nueva")
    void respuestaNula() {
        ReporteMapper mapper = Mappers.getMapper(ReporteMapper.class);
        Reporte reporte = new Reporte();
        mapper.actualizar(reporte, "EN_REVISION", "Lo vemos");
        mapper.actualizar(reporte, "CERRADO", null);
        assertEquals("CERRADO", reporte.getEstado());
        assertEquals("Lo vemos", reporte.getRespuesta());
    }

    @Test
    @DisplayName("Al editar, un campo opcional vacío se borra y los demás datos se conservan")
    void editarProductoYZona() {
        Producto producto = new Producto();
        producto.setId(3);
        producto.setActivo(true);
        producto.setFotoUrl("https://foto");
        Mappers.getMapper(ProductoMapper.class).actualizar(producto,
                new ProductoUpdateDTO("Mango", 2.5, null, null));
        assertEquals("Mango", producto.getNombre());
        assertNull(producto.getFotoUrl());
        assertEquals(3, producto.getId());
        assertTrue(producto.getActivo());

        Administrador admin = new Administrador();
        admin.setNombre("Admin");
        ZonaRequestDTO dto = new ZonaRequestDTO();
        dto.setNombre("Zona");
        dto.setTipoZona(TipoZona.REASIGNACION);
        dto.setCapacidadMaxima(4);
        var poligono = GeoUtils.crearPoligono(List.of(List.of(-78.5, -7.1),
                List.of(-78.4, -7.1), List.of(-78.4, -7.0), List.of(-78.5, -7.1)));
        ZonaMapper mapper = Mappers.getMapper(ZonaMapper.class);
        Zona zona = mapper.toEntity(dto, poligono, admin);
        assertEquals("Zona", zona.getNombre());
        dto.setNombre("Otra");
        mapper.actualizar(zona, dto, poligono);
        mapper.cambiarActiva(zona, false);
        assertEquals("Otra", zona.getNombre());
        assertSame(admin, zona.getAdministrador());
        assertSame(poligono, zona.getGeometria());
        assertFalse(zona.getActiva());
    }
}
