package com.example.Qatu.repository;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

import com.example.Qatu.dto.PaginaResponseDTO;
import com.example.Qatu.dto.ReporteResponseDTO;
import com.example.Qatu.dto.UltimaUbicacionDTO;
import com.example.Qatu.dto.VendedorMapaDTO;
import com.example.Qatu.dto.VendedorResponseDTO;
import com.example.Qatu.dto.ZonaOcupacionProjectionDTO;
import com.example.Qatu.exception.ResponseExceptionHandler;
import com.example.Qatu.job.InactividadVendedorJob;
import com.example.Qatu.mapper.ProductoMapper;
import com.example.Qatu.mapper.ReporteMapper;
import com.example.Qatu.mapper.SugerenciaMapper;
import com.example.Qatu.mapper.VendedorMapper;
import com.example.Qatu.models.Administrador;
import com.example.Qatu.models.Categoria;
import com.example.Qatu.models.Producto;
import com.example.Qatu.models.Reporte;
import com.example.Qatu.models.SugerenciaReasignacion;
import com.example.Qatu.models.Ubicacion;
import com.example.Qatu.models.UsuarioObservador;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.Zona;
import com.example.Qatu.models.enums.EstadoSugerencia;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.models.enums.Movilidad;
import com.example.Qatu.models.enums.TipoZona;
import com.example.Qatu.service.IWebSoketSevice;
import com.example.Qatu.service.impl.AdministradorService;
import com.example.Qatu.service.impl.VendedorService;
import com.example.Qatu.util.GeoUtils;
import com.example.Qatu.util.PaginacionUtils;

import org.mockito.Mockito;

// Ejecuta las consultas reales en H2. Las espaciales usan las funciones de geo-h2.sql,
// así que todavía deben probarse también con PostGIS.
@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.defer-datasource-initialization=true",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:geo-h2.sql",
        "spring.jpa.properties.hibernate.session_factory.statement_inspector="
                + "com.example.Qatu.repository.SqlCapturado"
})
class RepositoriosTest {

    private static final double LAT = -7.16;
    private static final double LNG = -78.5;
    private static final Pageable PAGINA = PaginacionUtils.crearPageable(0, 100);

    @Autowired private VendedorRepo vendedorRepo;
    @Autowired private UsuarioObservadorRepo observadorRepo;
    @Autowired private AdministradorRepo administradorRepo;
    @Autowired private ReporteRepo reporteRepo;
    @Autowired private ProductoRepo productoRepo;
    @Autowired private SugerenciaReasignacionRepo sugerenciaRepo;
    @Autowired private UbicacionRepo ubicacionRepo;
    @Autowired private ZonaRepo zonaRepo;
    @Autowired private TestEntityManager em;

    private final VendedorMapper vendedorMapper = Mappers.getMapper(VendedorMapper.class);

    private Categoria comida;
    private Categoria ropa;
    private Administrador admin;

    @BeforeEach
    void setUp() {
        comida = categoria("COMIDA");
        ropa = categoria("ROPA");

        admin = new Administrador();
        admin.setNombre("Admin");
        admin.setEmail("admin@qatu.com");
        admin.setPassword("x");
        em.persist(admin);
    }

    // ══ Datos de prueba ═══════════════════════════════════════════════════════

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
        v.setTipoMovilidad(Movilidad.CARRITO);
        v.setHorarioInicio(LocalTime.of(8, 0));
        v.setHorarioFin(LocalTime.of(18, 0));
        v.setCategoria(categoria);
        return v;
    }

    // @PrePersist siempre crea al vendedor PENDIENTE y oculto
    private Vendedor vendedor(int n, Categoria categoria, EstadoVendedor estado, boolean visible) {
        Vendedor v = em.persist(nuevo(n, categoria));
        v.setEstado(estado);
        v.setVisible(visible);
        return v;
    }

    private Vendedor activo(int n) {
        return vendedor(n, comida, EstadoVendedor.ACTIVO, true);
    }

    private Ubicacion ubicacion(Vendedor v, double lat, double lng, int minutosAtras) {
        Ubicacion u = new Ubicacion();
        u.setVendedor(v);
        u.setCoordenada(GeoUtils.crearPunto(lat, lng));
        em.persist(u);
        u.setTimestamp(LocalDateTime.now().minusMinutes(minutosAtras));
        em.flush();
        return u;
    }

    // Cuadrado de 0.01 grados de lado centrado en el punto
    private Zona zona(TipoZona tipo, int capacidad, double lat, double lng, LocalDateTime expira) {
        double d = 0.005;
        Zona z = new Zona();
        z.setNombre("Zona");
        z.setTipoZona(tipo);
        z.setCapacidadMaxima(capacidad);
        z.setFechaExpiracion(expira);
        z.setAdministrador(admin);
        z.setGeometria(GeoUtils.crearPoligono(List.of(
                List.of(lng - d, lat - d), List.of(lng + d, lat - d),
                List.of(lng + d, lat + d), List.of(lng - d, lat + d),
                List.of(lng - d, lat - d))));
        return em.persistAndFlush(z);
    }

    private void limpiar() {
        em.flush();
        em.clear();
        SqlCapturado.SQL.clear();
    }

    // Ejecuta la operación y comprueba cuántas consultas hace y que no pida datos de más
    private <T> T conConsultas(int maximo, Supplier<T> operacion) {
        limpiar();
        T resultado = operacion.get();
        assertTrue(SqlCapturado.SQL.size() <= maximo,
                "Consultas: " + SqlCapturado.SQL.size() + " " + SqlCapturado.SQL);
        for (String sql : SqlCapturado.SQL) {
            for (String columna : List.of("password", "dni", "fcm_token", "geometria")) {
                // dni_verificado_en es solo una fecha: no muestra el DNI
                assertFalse(sql.replace("dni_verificado_en", "").contains(columna), columna + " en: " + sql);
            }
        }
        return resultado;
    }

    private AdministradorService administradorService() {
        return new AdministradorService(null, vendedorRepo, vendedorMapper, null,
                Mappers.getMapper(ReporteMapper.class), reporteRepo, ubicacionRepo);
    }

    private PaginaResponseDTO<VendedorMapaDTO> mapa(String categoria, int tamanio) {
        return new VendedorService(vendedorMapper, vendedorRepo, null, null, ubicacionRepo, null, null)
                .listarVendedoresActivosEnMapa(categoria, 0, tamanio);
    }

    // ══ Cuentas ═══════════════════════════════════════════════════════════════

    @Test
    @DisplayName("El email se busca en las tres tablas sin distinguir mayúsculas")
    void emailUnicoEntreTablas() {
        activo(1);
        UsuarioObservador observador = new UsuarioObservador();
        observador.setNombre("Ana");
        observador.setDni("87654321");
        observador.setEmail("ana@qatu.com");
        observador.setTelefono("987654321");
        observador.setPassword("x");
        em.persistAndFlush(observador);

        for (String email : List.of("V1@Qatu.com", "ANA@qatu.com", "Admin@QATU.com")) {
            assertTrue(vendedorRepo.existsByEmail(email), email);
            assertTrue(observadorRepo.existsByEmail(email), email);
        }
        assertFalse(vendedorRepo.existsByEmail("libre@qatu.com"));
        assertFalse(observadorRepo.existsByEmail("libre@qatu.com"));
    }

    @Test
    @DisplayName("La autenticación solo trae los datos de la cuenta")
    void cuentaMinima() {
        Vendedor v = activo(1);
        limpiar();

        var cuenta = vendedorRepo.findCuentaByEmail("v1@qatu.com").orElseThrow();
        assertEquals(v.getId(), cuenta.getId());
        assertEquals("x", cuenta.getPassword());
        assertEquals("admin@qatu.com",
                administradorRepo.findCuentaByEmail("admin@qatu.com").orElseThrow().getEmail());
        assertTrue(observadorRepo.findCuentaByEmail("v1@qatu.com").isEmpty());

        assertEquals(3, SqlCapturado.SQL.size());
        assertTrue(SqlCapturado.SQL.stream().noneMatch(s ->
                s.contains("dni") || s.contains("telefono") || s.contains("fcm_token")));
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

    // ══ Listados ══════════════════════════════════════════════════════════════

    @Test
    @DisplayName("El tamaño de página se limita a 100")
    void tamanioMaximo() {
        assertEquals(100, PaginacionUtils.crearPageable(0, 5000).getPageSize());
        assertEquals(20, PaginacionUtils.crearPageable(0, 20).getPageSize());
    }

    @Test
    @DisplayName("Los listados de vendedores usan una consulta y traen todos sus campos")
    void listadoDeVendedores() {
        for (int i = 1; i <= 5; i++) {
            vendedor(i, i % 2 == 0 ? comida : ropa, EstadoVendedor.ACTIVO, true);
        }
        vendedor(6, comida, EstadoVendedor.SUSPENDIDO, false);

        // Con la página llena se agrega la consulta del total
        PaginaResponseDTO<VendedorResponseDTO> pagina = conConsultas(2,
                () -> administradorService().listarVendedores(EstadoVendedor.ACTIVO, 0, 2));
        assertEquals(2, pagina.getContenido().size());
        assertEquals(5, pagina.getTotalElementos());

        VendedorResponseDTO dto = pagina.getContenido().get(0);
        assertEquals("v5@qatu.com", dto.getEmail()); // el más reciente primero
        assertEquals("000000005", dto.getTelefono());
        assertEquals("CARRITO", dto.getTipoMovilidad());
        assertEquals("ACTIVO", dto.getEstado());
        assertEquals("ROPA", dto.getNombreCategoria());
        assertEquals(true, dto.getVisible());
        assertEquals(LocalTime.of(8, 0), dto.getHorarioInicio());
        assertNotNull(dto.getCreatedAt());

        assertEquals(6, administradorService().listarVendedores(null, 0, 20).getTotalElementos());
        assertEquals(6, conConsultas(1, () -> vendedorRepo.findListado(PageRequest.of(0, 20))).getTotalElements());
    }

    @Test
    @DisplayName("Los reportes usan una consulta y traen el nombre del vendedor")
    void listadoDeReportes() {
        Vendedor primero = null;
        for (int i = 1; i <= 5; i++) {
            Reporte r = new Reporte();
            r.setAsunto("Asunto " + i);
            r.setDescripcion("Descripción");
            r.setRespuesta("Respuesta " + i);
            r.setVendedor(activo(i));
            em.persist(r);
            primero = primero == null ? r.getVendedor() : primero;
        }

        PaginaResponseDTO<ReporteResponseDTO> pagina = conConsultas(2,
                () -> administradorService().listarReportes(null, 0, 2));
        assertEquals(5, pagina.getTotalElementos());

        ReporteResponseDTO dto = pagina.getContenido().get(0);
        assertEquals("Asunto 5", dto.getAsunto());
        assertEquals("Vendedor 5", dto.getVendedorNombre());
        assertEquals("Respuesta 5", dto.getRespuesta());
        assertEquals("ABIERTO", dto.getEstado());
        assertNotNull(dto.getUpdatedAt());

        assertEquals(5, reporteRepo.findListadoByEstado("ABIERTO", PAGINA).getTotalElements());
        assertEquals(0, reporteRepo.findListadoByEstado("CERRADO", PAGINA).getTotalElements());
        assertEquals(1, reporteRepo.findListadoByVendedorId(primero.getId(), PAGINA)
                .getTotalElements());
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

        ReporteResponseDTO dto = administradorService()
                .actualizarReporte(reporte.getId(), "CERRADO", "Problema resuelto");

        assertEquals("CERRADO", dto.getEstado());
        assertEquals("Problema resuelto", dto.getRespuesta());
        assertTrue(dto.getUpdatedAt().isAfter(antigua));
    }

    @Test
    @DisplayName("El catálogo público solo muestra productos activos de vendedores activos")
    void catalogo() {
        Vendedor v = activo(1);
        Producto visible = new Producto();
        visible.setNombre("Pan");
        visible.setPrecio(2.5);
        visible.setVendedor(v);
        em.persist(visible);
        Producto eliminado = new Producto();
        eliminado.setNombre("Eliminado");
        eliminado.setPrecio(1.0);
        eliminado.setVendedor(v);
        em.persist(eliminado);
        eliminado.setActivo(false);

        var publico = conConsultas(1, () -> productoRepo.findCatalogoPublico(v.getId(), PAGINA));
        assertEquals(1, publico.getTotalElements());
        var dto = Mappers.getMapper(ProductoMapper.class)
                .desdeProyeccion(publico.getContent().get(0));
        assertEquals("Pan", dto.getNombre());
        assertEquals(2.5, dto.getPrecio());
        assertEquals(v.getId(), dto.getVendedorId());
        assertEquals("Vendedor 1", dto.getNombreVendedor());
        assertNotNull(dto.getFechaCreacion());

        em.find(Vendedor.class, v.getId()).setEstado(EstadoVendedor.SUSPENDIDO);
        em.flush();
        assertEquals(0, productoRepo.findCatalogoPublico(v.getId(), PAGINA).getTotalElements());
        assertEquals(1, productoRepo.findCatalogo(v.getId(), PAGINA).getTotalElements());
    }

    // ══ Sugerencias ═══════════════════════════════════════════════════════════

    @Test
    @DisplayName("Las sugerencias no cargan el polígono, y responder no reinicia la espera")
    void sugerencias() {
        Vendedor v = activo(1);
        SugerenciaReasignacion s = new SugerenciaReasignacion();
        s.setVendedor(v);
        s.setZona(zona(TipoZona.REASIGNACION, 5, LAT, LNG, null));
        s.setUbicacion(ubicacion(v, LAT, LNG, 0));
        em.persist(s);
        s.setEstado(EstadoSugerencia.IGNORADA);

        var pagina = conConsultas(1, () ->
                sugerenciaRepo.findByVendedorIdOrderByFechaEnvioDesc(v.getId(), PAGINA));
        var dto = Mappers.getMapper(SugerenciaMapper.class)
                .desdeProyeccion(pagina.getContent().get(0));
        assertEquals("Vendedor 1", dto.getNombreVendedor());
        assertEquals("Zona", dto.getNombreZona());
        assertEquals("REASIGNACION", dto.getTipoZona());
        assertEquals("IGNORADA", dto.getEstado());

        LocalDateTime ahora = LocalDateTime.now();
        assertTrue(sugerenciaRepo.existsByVendedorIdAndFechaEnvioAfter(
                v.getId(), ahora.minusMinutes(30)));
        assertFalse(sugerenciaRepo.existsByVendedorIdAndFechaEnvioAfter(
                v.getId(), ahora.plusMinutes(1)));
    }

    // ══ Mapa ══════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("El mapa trae todo en una consulta y omite ocultos, suspendidos y sin ubicación")
    void mapa_filtros() {
        for (int i = 1; i <= 3; i++) {
            ubicacion(activo(i), LAT, LNG, 0);
        }
        ubicacion(vendedor(4, ropa, EstadoVendedor.ACTIVO, true), LAT, LNG, 0);
        ubicacion(vendedor(5, comida, EstadoVendedor.ACTIVO, false), LAT, LNG, 0);
        ubicacion(vendedor(6, comida, EstadoVendedor.SUSPENDIDO, true), LAT, LNG, 0);
        activo(7); // sin ubicación
        ubicacion(activo(8), LAT, LNG, 0).setActivo(false);

        PaginaResponseDTO<VendedorMapaDTO> todos = conConsultas(1, () -> mapa(null, 100));
        assertEquals(4, todos.getTotalElementos());

        VendedorMapaDTO dto = todos.getContenido().get(0);
        assertEquals("Vendedor 1", dto.getNombreNegocio());
        assertEquals("COMIDA", dto.getCategoria());
        assertEquals("CARRITO", dto.getMovilidad());
        assertEquals(true, dto.getVisible());
        assertEquals(LAT, dto.getLat(), 1e-9);
        assertEquals(LNG, dto.getLng(), 1e-9);

        // El filtro se aplica antes de paginar
        PaginaResponseDTO<VendedorMapaDTO> pagina = conConsultas(2, () -> mapa("comida", 2));
        assertEquals(2, pagina.getContenido().size());
        assertEquals(3, pagina.getTotalElementos());
        assertEquals(2, pagina.getTotalPaginas());
    }

    @Test
    @DisplayName("Con varias ubicaciones activas se usa solo la más reciente")
    void ubicacionesDuplicadas() {
        Vendedor v = activo(1);
        ubicacion(v, LAT + 1, LNG, 5);
        Ubicacion reciente = ubicacion(v, LAT, LNG, 1);

        // Misma fecha: gana el id mayor
        Vendedor empate = activo(2);
        LocalDateTime fecha = LocalDateTime.now();
        ubicacion(empate, LAT + 1, LNG, 0).setTimestamp(fecha);
        ubicacion(empate, LAT, LNG, 0).setTimestamp(fecha);
        limpiar();

        PaginaResponseDTO<VendedorMapaDTO> mapa = mapa(null, 100);
        assertEquals(2, mapa.getTotalElementos());
        mapa.getContenido().forEach(d -> assertEquals(LAT, d.getLat(), 1e-9));

        assertEquals(reciente.getId(), ubicacionRepo
                .findFirstByVendedorIdAndActivoTrueOrderByTimestampDesc(v.getId())
                .orElseThrow().getId());
        assertEquals(2, ubicacionRepo.contarEnRadio(LAT, LNG, 100));
        assertEquals(0, ubicacionRepo.contarEnRadio(LAT + 1, LNG, 100));
    }

    @Test
    @DisplayName("Sin señal: solo visibles y activos, con su última ubicación y su fecha")
    void sinSenal() {
        Vendedor perdido = activo(1);
        ubicacion(perdido, LAT + 1, LNG, 90).setActivo(false);
        Ubicacion ultima = ubicacion(perdido, LAT, LNG, 60);
        ultima.setActivo(false);

        // Quien se ocultó, quien fue suspendido y quien sigue enviando no aparecen
        ubicacion(vendedor(2, comida, EstadoVendedor.ACTIVO, false), LAT, LNG, 60).setActivo(false);
        ubicacion(vendedor(3, comida, EstadoVendedor.SUSPENDIDO, true), LAT, LNG, 60).setActivo(false);
        Vendedor enVivo = activo(4);
        ubicacion(enVivo, LAT, LNG, 60).setActivo(false);
        ubicacion(enVivo, LAT, LNG, 0);
        activo(5); // nunca envió su ubicación
        LocalDateTime fecha = ultima.getTimestamp();
        limpiar();

        PaginaResponseDTO<UltimaUbicacionDTO> lista =
                conConsultas(1, () -> administradorService().listarSinSenal(0, 100));

        assertEquals(1, lista.getTotalElementos());
        UltimaUbicacionDTO dto = lista.getContenido().get(0);
        assertEquals("Vendedor 1", dto.getNombreNegocio());
        assertEquals("COMIDA", dto.getCategoria());
        assertEquals("CARRITO", dto.getMovilidad());
        assertEquals(LAT, dto.getLat(), 1e-9);
        assertEquals(LNG, dto.getLng(), 1e-9);
        assertEquals(fecha.withNano(0), dto.getUltimaVez().withNano(0));
    }

    // ══ Congestión ════════════════════════════════════════════════════════════

    @Test
    @DisplayName("El conteo respeta el radio y omite a ocultos y suspendidos")
    void conteoEnRadio() {
        ubicacion(activo(1), LAT, LNG, 0);
        ubicacion(activo(2), LAT + 0.0015, LNG, 0); // unos 167 m
        ubicacion(vendedor(3, comida, EstadoVendedor.ACTIVO, false), LAT, LNG, 0);
        ubicacion(vendedor(4, comida, EstadoVendedor.SUSPENDIDO, true), LAT, LNG, 0);

        assertEquals(1, ubicacionRepo.contarEnRadio(LAT, LNG, 100));
        assertEquals(2, ubicacionRepo.contarEnRadio(LAT, LNG, 200));
    }

    @Test
    @DisplayName("El heatmap devuelve un punto por celda con su total")
    void heatmap() {
        double celda = 100 / 111320.0;
        double lat = Math.rint(LAT / celda) * celda;
        double lng = Math.rint(LNG / celda) * celda;
        for (int i = 1; i <= 3; i++) {
            ubicacion(activo(i), lat + i * 0.00001, lng, 0);
        }
        ubicacion(activo(4), lat + 10 * celda, lng, 0);
        ubicacion(vendedor(5, comida, EstadoVendedor.ACTIVO, false), lat, lng, 0);

        List<Object[]> filas = ubicacionRepo.findPuntosActivosConDensidad(100);

        assertEquals(2, filas.size());
        Map<Long, Object[]> porTotal = filas.stream().collect(Collectors.toMap(
                f -> ((Number) f[2]).longValue(), f -> f));
        assertEquals(lat, ((Number) porTotal.get(3L)[0]).doubleValue(), 1e-9);
        assertEquals(lng, ((Number) porTotal.get(3L)[1]).doubleValue(), 1e-9);
        assertTrue(porTotal.containsKey(1L));
    }

    // ══ Zonas ═════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Las zonas vencidas o desactivadas no aparecen")
    void zonasVigentes() {
        LocalDateTime ahora = LocalDateTime.now();
        Zona permanente = zona(TipoZona.RESTRINGIDA, 0, LAT, LNG, null);
        Zona futura = zona(TipoZona.REASIGNACION, 5, LAT, LNG, ahora.plusDays(1));
        zona(TipoZona.REASIGNACION, 5, LAT, LNG, ahora.minusMinutes(1));
        zona(TipoZona.REASIGNACION, 5, LAT, LNG, null).setActiva(false);
        em.flush();

        assertEquals(List.of(permanente.getId(), futura.getId()),
                zonaRepo.findVigentes(ahora).stream().map(Zona::getId).sorted().toList());
        assertEquals(List.of(futura.getId()),
                zonaRepo.findVigentesByTipo(TipoZona.REASIGNACION, ahora).stream()
                        .map(Zona::getId).toList());
    }

    @Test
    @DisplayName("En un punto con varias zonas gana la restringida vigente")
    void zonaEnPunto_prioridad() {
        LocalDateTime ahora = LocalDateTime.now();
        zona(TipoZona.REASIGNACION, 5, LAT, LNG, null);
        Zona restringida = zona(TipoZona.RESTRINGIDA, 0, LAT, LNG, ahora.plusDays(1));

        List<ZonaOcupacionProjectionDTO> zonas = zonaRepo.findZonasConOcupacionEnPunto(LAT, LNG);
        assertEquals(1, zonas.size());
        assertEquals("RESTRINGIDA", zonas.get(0).getTipoZona());

        restringida.setFechaExpiracion(ahora.minusMinutes(1));
        em.flush();
        assertEquals("REASIGNACION",
                zonaRepo.findZonasConOcupacionEnPunto(LAT, LNG).get(0).getTipoZona());

        assertTrue(zonaRepo.findZonasConOcupacionEnPunto(LAT + 1, LNG).isEmpty());
    }

    @Test
    @DisplayName("La ocupación cuenta una vez a cada vendedor activo y visible")
    void zonaEnPunto_ocupacion() {
        zona(TipoZona.REASIGNACION, 5, LAT, LNG, null);
        Vendedor duplicado = activo(1);
        ubicacion(duplicado, LAT, LNG, 5);
        ubicacion(duplicado, LAT, LNG, 1);
        ubicacion(activo(2), LAT, LNG, 0);
        ubicacion(activo(3), LAT + 1, LNG, 0); // fuera de la zona
        ubicacion(vendedor(4, comida, EstadoVendedor.ACTIVO, false), LAT, LNG, 0);
        ubicacion(vendedor(5, comida, EstadoVendedor.SUSPENDIDO, true), LAT, LNG, 0);

        ZonaOcupacionProjectionDTO zona =
                zonaRepo.findZonasConOcupacionEnPunto(LAT, LNG).get(0);
        assertEquals(2L, zona.getVendedoresActuales());
        assertEquals(5, zona.getCapacidadMaxima());
    }

    @Test
    @DisplayName("Solo se sugiere la zona vigente más cercana con cupo")
    void zonaMasCercana() {
        LocalDateTime ahora = LocalDateTime.now();
        zona(TipoZona.RESTRINGIDA, 10, LAT, LNG, null);
        zona(TipoZona.REASIGNACION, 10, LAT + 0.02, LNG, ahora.minusMinutes(1)); // vencida
        Zona cercana = zona(TipoZona.REASIGNACION, 5, LAT + 0.04, LNG, null);
        Zona lejana = zona(TipoZona.REASIGNACION, 5, LAT + 0.08, LNG, ahora.plusDays(1));

        // Un suspendido y un oculto no quitan cupo; con 1 de 5 (20%) sigue disponible
        ubicacion(activo(1), LAT + 0.04, LNG, 0);
        ubicacion(vendedor(2, comida, EstadoVendedor.SUSPENDIDO, true), LAT + 0.04, LNG, 0);
        ubicacion(vendedor(3, comida, EstadoVendedor.ACTIVO, false), LAT + 0.04, LNG, 0);

        List<Zona> zonas = zonaRepo.findZonasReasignacionDisponibles(LAT, LNG);
        assertEquals(List.of(cercana.getId()), zonas.stream().map(Zona::getId).toList());

        // Con 2 de 5 (40%) deja de estar disponible
        ubicacion(activo(4), LAT + 0.04, LNG, 0);
        assertEquals(List.of(lejana.getId()),
                zonaRepo.findZonasReasignacionDisponibles(LAT, LNG).stream()
                        .map(Zona::getId).toList());
    }

    // ══ Desactivación de ubicaciones ══════════════════════════════════════════

    @Test
    @DisplayName("Al suspender a un vendedor se desactivan sus ubicaciones y las de nadie más")
    void desactivarPorVendedor() {
        Vendedor v = activo(1);
        Ubicacion suya = ubicacion(v, LAT, LNG, 0);
        Ubicacion ajena = ubicacion(activo(2), LAT, LNG, 0);
        limpiar();

        ubicacionRepo.desactivarPorVendedor(v.getId());
        // Solo toca las activas, no todo el historial
        assertTrue(SqlCapturado.SQL.get(0).matches("(?s).*where.*activo.*"),
                SqlCapturado.SQL.toString());
        em.clear();

        assertFalse(em.find(Ubicacion.class, suya.getId()).getActivo());
        assertTrue(em.find(Ubicacion.class, ajena.getId()).getActivo());
    }

    @Test
    @DisplayName("El job cierra todas las vencidas sin importar el estado, con dos consultas")
    void jobDeInactividad() {
        Vendedor vencido = activo(1);
        Ubicacion vieja1 = ubicacion(vencido, LAT, LNG, 30);
        Ubicacion vieja2 = ubicacion(vencido, LAT, LNG, 20);

        Vendedor suspendido = vendedor(2, comida, EstadoVendedor.SUSPENDIDO, false);
        Ubicacion suspendida = ubicacion(suspendido, LAT, LNG, 30);

        // Tiene una vieja y otra reciente: se cierra la vieja, pero sigue en el mapa
        Vendedor vigente = activo(3);
        Ubicacion duplicada = ubicacion(vigente, LAT, LNG, 30);
        Ubicacion reciente = ubicacion(vigente, LAT, LNG, 1);

        IWebSoketSevice webSocket = Mockito.mock(IWebSoketSevice.class);
        limpiar();
        new InactividadVendedorJob(ubicacionRepo, webSocket).marcarVendedoresInactivos();
        assertEquals(2, SqlCapturado.SQL.size());
        em.clear();

        for (Ubicacion u : List.of(vieja1, vieja2, suspendida, duplicada)) {
            assertFalse(em.find(Ubicacion.class, u.getId()).getActivo());
        }
        assertTrue(em.find(Ubicacion.class, reciente.getId()).getActivo());

        Mockito.verify(webSocket).emitirVendedorInactivo(vencido.getId());
        Mockito.verify(webSocket).emitirVendedorInactivo(suspendido.getId());
        Mockito.verifyNoMoreInteractions(webSocket);
    }
}
