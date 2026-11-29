package com.example.Qatu.repository;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.example.Qatu.dto.ReporteResponseDTO;
import com.example.Qatu.exception.ResponseExceptionHandler;
import com.example.Qatu.mapper.ReporteMapper;
import com.example.Qatu.models.Categoria;
import com.example.Qatu.models.Reporte;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.models.enums.Movilidad;
import com.example.Qatu.service.impl.AdministradorService;
import com.example.Qatu.util.PaginacionUtils;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

// H2 no admite las columnas geography, así que solo se prueban tablas sin geometría
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class RepositoriosTest {

    @Autowired private VendedorRepo vendedorRepo;
    @Autowired private ReporteRepo reporteRepo;
    @Autowired private TestEntityManager em;

    private Categoria comida;
    private Categoria ropa;

    @BeforeEach
    void setUp() {
        comida = categoria("COMIDA");
        ropa = categoria("ROPA");
    }

    private Categoria categoria(String nombre) {
        Categoria categoria = new Categoria();
        categoria.setNombre(nombre);
        return em.persist(categoria);
    }

    private Vendedor nuevo(int n, Categoria categoria) {
        Vendedor v = new Vendedor();
        v.setNombre("Vendedor " + n);
        v.setEmail("v" + n + "@qatu.com");
        v.setPassword("x");
        v.setDni(String.format("%08d", n));
        v.setTelefono(String.format("%09d", n));
        v.setTipoMovilidad(Movilidad.FIJO);
        v.setHorarioInicio(LocalTime.of(8, 0));
        v.setHorarioFin(LocalTime.of(18, 0));
        v.setCategoria(categoria);
        return v;
    }

    // @PrePersist siempre crea al vendedor PENDIENTE y oculto
    private Vendedor guardar(int n, Categoria categoria, EstadoVendedor estado, boolean visible) {
        Vendedor v = em.persist(nuevo(n, categoria));
        v.setEstado(estado);
        v.setVisible(visible);
        return v;
    }

    @Test
    @DisplayName("El filtro por categoría se aplica antes de paginar y los totales son correctos")
    void filtroPorCategoria() {
        guardar(1, ropa, EstadoVendedor.ACTIVO, true);
        guardar(2, ropa, EstadoVendedor.ACTIVO, true);
        Vendedor primero = guardar(3, comida, EstadoVendedor.ACTIVO, true);
        guardar(4, comida, EstadoVendedor.ACTIVO, false);
        guardar(5, comida, EstadoVendedor.SUSPENDIDO, true);
        guardar(6, comida, EstadoVendedor.ACTIVO, true);
        em.flush();

        Pageable pageable = PaginacionUtils.crearPageable(0, 1, Sort.by("id"));
        Page<Vendedor> page = vendedorRepo.findByEstadoAndVisibleTrueAndCategoria_NombreIgnoreCase(
                EstadoVendedor.ACTIVO, "comida", pageable);

        assertEquals(List.of(primero), page.getContent());
        assertEquals(2, page.getTotalElements());
        assertEquals(2, page.getTotalPages());
    }

    @Test
    @DisplayName("El tamaño de página se limita a 100")
    void tamanioMaximo() {
        assertEquals(100, PaginacionUtils.crearPageable(0, 5000, Sort.unsorted()).getPageSize());
        assertEquals(20, PaginacionUtils.crearPageable(0, 20, Sort.unsorted()).getPageSize());
    }

    @Test
    @DisplayName("Un DNI repetido rechazado por la base se convierte en 409")
    void dniDuplicado() {
        vendedorRepo.saveAndFlush(nuevo(1, comida));
        assertTrue(vendedorRepo.existsByDni("00000001"));
        assertTrue(vendedorRepo.existsByTelefono("000000001"));

        Vendedor repetido = nuevo(2, comida);
        repetido.setDni("00000001");
        DataIntegrityViolationException ex = assertThrows(DataIntegrityViolationException.class,
                () -> vendedorRepo.saveAndFlush(repetido));

        var respuesta = new ResponseExceptionHandler().handleDataIntegrity(
                ex, new ServletWebRequest(new MockHttpServletRequest()));
        assertEquals(409, respuesta.getStatus());
        assertFalse(respuesta.getDetail().contains("00000001"));
    }

    @Test
    @DisplayName("La respuesta del reporte incluye la respuesta del admin y el updatedAt nuevo")
    void reporteActualizado() {
        Reporte reporte = new Reporte();
        reporte.setAsunto("Asunto de prueba");
        reporte.setDescripcion("Descripción de prueba del reporte");
        reporte.setVendedor(em.persist(nuevo(1, comida)));
        em.persistAndFlush(reporte);

        // Fecha antigua para comprobar que se renueva
        LocalDateTime antigua = LocalDateTime.of(2020, 1, 1, 0, 0);
        em.getEntityManager()
                .createQuery("UPDATE Reporte r SET r.updatedAt = :fecha WHERE r.id = :id")
                .setParameter("fecha", antigua)
                .setParameter("id", reporte.getId())
                .executeUpdate();
        em.clear();

        AdministradorService service = new AdministradorService(null, null, null, null,
                Mappers.getMapper(ReporteMapper.class), reporteRepo);
        ReporteResponseDTO dto =
                service.actualizarReporte(reporte.getId(), "CERRADO", "Problema resuelto");

        assertEquals("CERRADO", dto.getEstado());
        assertEquals("Problema resuelto", dto.getRespuesta());
        assertTrue(dto.getUpdatedAt().isAfter(antigua));
    }
}
