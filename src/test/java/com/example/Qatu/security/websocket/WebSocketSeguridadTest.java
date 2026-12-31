package com.example.Qatu.security.websocket;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.springframework.web.socket.sockjs.client.RestTemplateXhrTransport;
import org.springframework.web.socket.sockjs.client.SockJsClient;
import org.springframework.web.socket.sockjs.client.Transport;
import org.springframework.web.socket.sockjs.client.WebSocketTransport;

import com.example.Qatu.dto.UbicacionEventDTO;
import com.example.Qatu.job.InactividadVendedorJob;
import com.example.Qatu.job.RevisionWebSocketJob;
import com.example.Qatu.models.enums.EstadoObservador;
import com.example.Qatu.repository.AdministradorRepo;
import com.example.Qatu.repository.UsuarioObservadorRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.projection.CuentaObservadorProjection;
import com.example.Qatu.security.CustomUserDetails;
import com.example.Qatu.security.JwtTokenUtil;
import com.example.Qatu.service.impl.WebSocketService;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

// Servidor, JWT y clientes STOMP reales; solo se simulan los repositorios
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSocketSeguridadTest {

    private static final String EMAIL = "ana@email.com";
    private static final String UBICACIONES = "/topic/mapa/ubicaciones";
    private static final String NULO = String.valueOf((char) 0);

    @LocalServerPort private int puerto;
    @Value("${jwt.secret}") private String secreto;

    @Autowired private JwtTokenUtil jwtTokenUtil;
    @Autowired private WebSocketService webSocketService;
    @Autowired private RevisionWebSocketJob revision;
    @Autowired private SesionesWebSocket sesiones;
    @Autowired private PlatformTransactionManager transacciones;

    @MockitoBean private UsuarioObservadorRepo observadorRepo;
    @MockitoBean private VendedorRepo vendedorRepo;
    @MockitoBean private AdministradorRepo administradorRepo;
    @MockitoBean private InactividadVendedorJob job;

    private final List<Cliente> clientes = new ArrayList<>();
    private volatile EstadoObservador estado;

    private record Cuenta(EstadoObservador estado) implements CuentaObservadorProjection {
        public Integer getId() { return 1; }
        public String getNombre() { return "Ana"; }
        public String getEmail() { return EMAIL; }
        public String getPassword() { return "x"; }
        public EstadoObservador getEstado() { return estado; }
    }

    @BeforeEach
    void setUp() {
        estado = EstadoObservador.ACTIVO;
        when(observadorRepo.findCuentaByEmail(EMAIL))
                .thenAnswer(inv -> Optional.of(new Cuenta(estado)));
    }

    @AfterEach
    void cerrarClientes() {
        clientes.forEach(Cliente::desconectar);
        esperar(() -> sesiones.obtenerAutenticadas().isEmpty());
    }

    // ══ Cliente de prueba ═════════════════════════════════════════════════════

    private class Cliente extends StompSessionHandlerAdapter {
        final CountDownLatch conectado = new CountDownLatch(1);
        final CountDownLatch cerrado = new CountDownLatch(1);
        final BlockingQueue<String> errores = new LinkedBlockingQueue<>();
        final BlockingQueue<String> eventos = new LinkedBlockingQueue<>();
        volatile StompSession sesion;

        @Override
        public void afterConnected(StompSession s, StompHeaders h) {
            sesion = s;
            conectado.countDown();
        }

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return byte[].class;
        }

        // Aquí llegan los ERROR de STOMP
        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            errores.add(String.valueOf(headers.getFirst("message")));
        }

        @Override
        public void handleTransportError(StompSession s, Throwable e) {
            cerrado.countDown();
        }

        void escuchar(String canal) {
            sesion.subscribe(canal, new StompFrameHandler() {
                @Override
                public Type getPayloadType(StompHeaders headers) {
                    return byte[].class;
                }

                @Override
                public void handleFrame(StompHeaders headers, Object payload) {
                    eventos.add(new String((byte[]) payload, StandardCharsets.UTF_8));
                }
            });
        }

        void desconectar() {
            if (sesion != null && sesion.isConnected()) {
                sesion.disconnect();
            }
        }

        void esperaConexion() throws Exception {
            assertTrue(conectado.await(8, TimeUnit.SECONDS), "No conectó: " + errores);
        }

        void esperaRechazo(String mensaje) throws Exception {
            assertEquals(mensaje, errores.poll(8, TimeUnit.SECONDS));
            assertTrue(cerrado.await(8, TimeUnit.SECONDS), "La conexión sigue abierta");
        }
    }

    private Cliente abrir(boolean sockJs, String authorization, WebSocketHttpHeaders http) {
        WebSocketClient transporte = new StandardWebSocketClient();
        String url = "ws://localhost:" + puerto + "/ws/mapa-native";
        if (sockJs) {
            List<Transport> transportes = List.of(
                    new WebSocketTransport(transporte), new RestTemplateXhrTransport());
            transporte = new SockJsClient(transportes);
            url = "http://localhost:" + puerto + "/ws/mapa";
        }

        StompHeaders stomp = new StompHeaders();
        if (authorization != null) {
            stomp.add("Authorization", authorization);
        }
        Cliente cliente = new Cliente();
        clientes.add(cliente);
        new WebSocketStompClient(transporte).connectAsync(url, http, stomp, cliente);
        return cliente;
    }

    private Cliente abrir(String authorization) {
        return abrir(false, authorization, new WebSocketHttpHeaders());
    }

    private Cliente conectado() throws Exception {
        Cliente cliente = abrir("Bearer " + token());
        cliente.esperaConexion();
        return cliente;
    }

    private String token() {
        return jwtTokenUtil.generateToken(cuenta(), 1);
    }

    private static CustomUserDetails cuenta() {
        return new CustomUserDetails(1, EMAIL, "x", "Ana", "USUARIO_OBSERVADOR",
                List.of(new SimpleGrantedAuthority("USUARIO_OBSERVADOR")));
    }

    private String token(String rol, int id, long milisegundos) {
        return Jwts.builder()
                .claims(Map.of("role", rol, "idUsuario", id, "huella", cuenta().getHuellaPassword()))
                .subject(EMAIL)
                .expiration(new Date(System.currentTimeMillis() + milisegundos))
                .signWith(Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    private void emitir(int vendedorId) {
        webSocketService.emitirUbicacionActualizada(UbicacionEventDTO.builder()
                .vendedorId(vendedorId).lat(-7.16).lng(-78.5).visible(true).build());
    }

    // La suscripción es asíncrona: emite hasta que el cliente recibe algo
    private void esperarSuscripcion(Cliente cliente) {
        esperar(() -> {
            emitir(0);
            return cliente.eventos.stream().anyMatch(e -> e.contains("\"vendedorId\":0"));
        });
    }

    private static void esperar(BooleanSupplier condicion) {
        long limite = System.currentTimeMillis() + 8000;
        while (!condicion.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < limite, "Se agotó el tiempo de espera");
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                fail(e);
            }
        }
    }

    private static boolean recibe(Cliente cliente, int vendedorId, long milisegundos)
            throws InterruptedException {
        long limite = System.currentTimeMillis() + milisegundos;
        String evento;
        while ((evento = cliente.eventos.poll(
                Math.max(0, limite - System.currentTimeMillis()), TimeUnit.MILLISECONDS)) != null) {
            if (evento.contains("\"vendedorId\":" + vendedorId + ",")) {
                return true;
            }
        }
        return false;
    }

    // ══ Conexión ══════════════════════════════════════════════════════════════

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    @DisplayName("Con un token válido se reciben eventos por SockJS y por la ruta nativa")
    void tokenValido(boolean sockJs) throws Exception {
        Cliente cliente = abrir(sockJs, "Bearer " + token(), new WebSocketHttpHeaders());
        cliente.esperaConexion();
        cliente.escuchar(UBICACIONES);
        esperarSuscripcion(cliente);

        emitir(7);
        assertTrue(recibe(cliente, 7, 5000));
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    @DisplayName("Sin token se rechaza la conexión en las dos rutas")
    void sinToken(boolean sockJs) throws Exception {
        abrir(sockJs, null, new WebSocketHttpHeaders())
                .esperaRechazo("Token inválido o vencido");
        assertTrue(sesiones.obtenerAutenticadas().isEmpty());
    }

    @Test
    @DisplayName("Se rechazan tokens inválidos, vencidos, sin Bearer o de otra cuenta")
    void tokensInvalidos() throws Exception {
        for (String authorization : List.of(
                "Bearer invalido",
                "Bearer ",
                token(),
                "Bearer " + token("USUARIO_OBSERVADOR", 1, -1000),
                "Bearer " + token("USUARIO_OBSERVADOR", 2, 60000),
                "Bearer " + token("ADMIN", 1, 60000))) {
            abrir(authorization).esperaRechazo("Token inválido o vencido");
        }
    }

    @Test
    @DisplayName("Un observador bloqueado no puede conectarse")
    void bloqueado() throws Exception {
        estado = EstadoObservador.BLOQUEADO;
        abrir("Bearer " + token()).esperaRechazo("Usuario deshabilitado");
    }

    @Test
    @DisplayName("Un error interno no muestra sus detalles al cliente")
    void errorInterno() throws Exception {
        when(observadorRepo.findCuentaByEmail(EMAIL))
                .thenThrow(new IllegalStateException("SQL-INTERNO"));
        abrir("Bearer " + token()).esperaRechazo("No se pudo procesar el mensaje");
    }

    @Test
    @DisplayName("El token al abrir la conexión HTTP no reemplaza al del CONNECT")
    void tokenSoloEnHttp() throws Exception {
        WebSocketHttpHeaders http = new WebSocketHttpHeaders();
        http.add("Authorization", "Bearer " + token());
        abrir(false, null, http).esperaRechazo("Token inválido o vencido");
    }

    @Test
    @DisplayName("No se puede escuchar sin CONNECT, aunque se abra con un token HTTP")
    void suscripcionSinConnect() throws Exception {
        BlockingQueue<String> recibidos = new LinkedBlockingQueue<>();
        CountDownLatch cerrado = new CountDownLatch(1);
        WebSocketHttpHeaders http = new WebSocketHttpHeaders();
        http.add("Authorization", "Bearer " + token());

        WebSocketSession sesion = new StandardWebSocketClient().execute(
                new TextWebSocketHandler() {
                    @Override
                    protected void handleTextMessage(WebSocketSession s, TextMessage m) {
                        recibidos.add(m.getPayload());
                    }

                    @Override
                    public void afterConnectionClosed(WebSocketSession s, CloseStatus c) {
                        cerrado.countDown();
                    }
                }, http, java.net.URI.create("ws://localhost:" + puerto + "/ws/mapa-native"))
                .get(8, TimeUnit.SECONDS);
        sesion.sendMessage(new TextMessage(
                "SUBSCRIBE\nid:1\ndestination:" + UBICACIONES + "\n\n" + NULO));

        String respuesta = recibidos.poll(8, TimeUnit.SECONDS);
        assertNotNull(respuesta);
        assertTrue(respuesta.startsWith(StompCommand.ERROR.name()), respuesta);
        assertTrue(cerrado.await(8, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("Una conexión no puede cambiar de cuenta con otro CONNECT")
    void segundoConnect() throws Exception {
        BlockingQueue<String> recibidos = new LinkedBlockingQueue<>();
        WebSocketSession sesion = new StandardWebSocketClient().execute(
                new TextWebSocketHandler() {
                    @Override
                    protected void handleTextMessage(WebSocketSession s, TextMessage m) {
                        recibidos.add(m.getPayload());
                    }
                }, "ws://localhost:" + puerto + "/ws/mapa-native").get(8, TimeUnit.SECONDS);
        TextMessage connect = new TextMessage("CONNECT\naccept-version:1.2\nhost:localhost\n"
                + "Authorization:Bearer " + token() + "\n\n" + NULO);

        sesion.sendMessage(connect);
        assertTrue(recibidos.poll(8, TimeUnit.SECONDS).startsWith("CONNECTED"));
        sesion.sendMessage(connect);
        assertTrue(recibidos.poll(8, TimeUnit.SECONDS).startsWith("ERROR"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "http://localhost:5173", "http://localhost:3000" })
    @DisplayName("Los orígenes de React pueden conectarse")
    void origenPermitido(String origen) throws Exception {
        WebSocketHttpHeaders http = new WebSocketHttpHeaders();
        http.setOrigin(origen);
        abrir(false, "Bearer " + token(), http).esperaConexion();
    }

    @Test
    @DisplayName("Un origen ajeno no puede conectarse ni con un token válido")
    void origenAjeno() {
        WebSocketHttpHeaders http = new WebSocketHttpHeaders();
        http.setOrigin("https://sitio-ajeno.example");
        StompHeaders stomp = new StompHeaders();
        stomp.add("Authorization", "Bearer " + token());

        Exception error = assertThrows(Exception.class, () ->
                new WebSocketStompClient(new StandardWebSocketClient()).connectAsync(
                        "ws://localhost:" + puerto + "/ws/mapa-native", http, stomp,
                        new StompSessionHandlerAdapter() { }).get(8, TimeUnit.SECONDS));
        assertTrue(error.getMessage().contains("403"), error.getMessage());
    }

    // ══ Permisos ══════════════════════════════════════════════════════════════

    @ParameterizedTest
    @ValueSource(strings = { "/topic/mapa/congestion", "/topic/mapa/zonas" })
    @DisplayName("También se pueden escuchar los otros canales del mapa")
    void otrosCanales(String canal) throws Exception {
        Cliente cliente = conectado();
        cliente.escuchar(canal);
        // Si el canal se hubiera rechazado, esta segunda suscripción no funcionaría
        cliente.escuchar(UBICACIONES);
        esperarSuscripcion(cliente);
        assertTrue(cliente.errores.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = { "/topic/**", "/topic/mapa/*", "/topic/otro", "/user/queue/x",
            "/topic/mapa/ubicaciones/", "/app/x" })
    @DisplayName("No se permiten comodines ni otros canales")
    void canalNoPermitido(String canal) throws Exception {
        Cliente cliente = conectado();
        cliente.escuchar(canal);
        cliente.esperaRechazo("Canal no permitido");
    }

    @ParameterizedTest
    @ValueSource(strings = { UBICACIONES, "/topic/mapa/zonas", "/app/x", "/user/1/queue/x" })
    @DisplayName("Ningún cliente puede enviar eventos, ni con una sesión válida")
    void envioBloqueado(String destino) throws Exception {
        Cliente victima = conectado();
        victima.escuchar(UBICACIONES);
        esperarSuscripcion(victima);

        Cliente atacante = conectado();
        atacante.sesion.send(destino, "{\"vendedorId\":99,}".getBytes(StandardCharsets.UTF_8));

        atacante.esperaRechazo("Operación no permitida");
        assertFalse(recibe(victima, 99, 500));
        assertTrue(victima.sesion.isConnected());
    }

    // ══ Conexiones abiertas ═══════════════════════════════════════════════════

    @Test
    @DisplayName("La revisión cierra las conexiones de una cuenta bloqueada")
    void revision_bloqueado() throws Exception {
        Cliente cliente = conectado();
        cliente.escuchar(UBICACIONES);
        esperarSuscripcion(cliente);

        revision.cerrarSesionesInvalidas();
        emitir(5);
        assertTrue(recibe(cliente, 5, 5000), "Una cuenta válida debe seguir conectada");

        estado = EstadoObservador.BLOQUEADO;
        revision.cerrarSesionesInvalidas();
        assertTrue(cliente.cerrado.await(8, TimeUnit.SECONDS));
        esperar(() -> sesiones.obtenerAutenticadas().isEmpty());
    }

    @Test
    @DisplayName("La revisión también cierra conexiones SockJS y cuentas eliminadas")
    void revision_eliminadaSockJs() throws Exception {
        Cliente cliente = abrir(true, "Bearer " + token(), new WebSocketHttpHeaders());
        cliente.esperaConexion();

        when(observadorRepo.findCuentaByEmail(EMAIL)).thenReturn(Optional.empty());
        revision.cerrarSesionesInvalidas();
        assertTrue(cliente.cerrado.await(8, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("Al cambiar la contraseña, la revisión cierra las conexiones abiertas con la anterior")
    void revision_contrasenaCambiada() throws Exception {
        Cliente cliente = conectado();
        CuentaObservadorProjection cambiada = mock(CuentaObservadorProjection.class);
        when(cambiada.getId()).thenReturn(1);
        when(cambiada.getEmail()).thenReturn(EMAIL);
        when(cambiada.getPassword()).thenReturn("y");
        when(cambiada.getEstado()).thenReturn(EstadoObservador.ACTIVO);
        when(observadorRepo.findCuentaByEmail(EMAIL)).thenReturn(Optional.of(cambiada));

        revision.cerrarSesionesInvalidas();
        assertTrue(cliente.cerrado.await(8, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("Al vencer el token no se puede escuchar más y la revisión cierra la conexión")
    void revision_vencido() throws Exception {
        String corto = "Bearer " + token("USUARIO_OBSERVADOR", 1, 6000);
        Cliente inactivo = abrir(corto);
        Cliente nuevo = abrir(corto);
        inactivo.esperaConexion();
        nuevo.esperaConexion();
        esperar(() -> sesiones.obtenerAutenticadas().values().stream()
                .allMatch(c -> c.estaVencida()));

        nuevo.escuchar(UBICACIONES);
        nuevo.esperaRechazo("Token inválido o vencido");

        revision.cerrarSesionesInvalidas();
        assertTrue(inactivo.cerrado.await(8, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("La revisión consulta una vez por cuenta y un fallo de la base no desconecta")
    void revision_consultas() throws Exception {
        Cliente primero = conectado();
        Cliente segundo = conectado();

        clearInvocations(observadorRepo);
        revision.cerrarSesionesInvalidas();
        verify(observadorRepo, times(1)).findCuentaByEmail(any());

        when(observadorRepo.findCuentaByEmail(EMAIL))
                .thenThrow(new IllegalStateException("base caída"));
        revision.cerrarSesionesInvalidas();
        assertFalse(primero.cerrado.await(500, TimeUnit.MILLISECONDS));
        assertTrue(segundo.sesion.isConnected());
    }

    // ══ Eventos ═══════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Los eventos se envían solo después de guardar, y nunca si la transacción falla")
    void eventosTrasGuardar() throws Exception {
        Cliente cliente = conectado();
        cliente.escuchar(UBICACIONES);
        esperarSuscripcion(cliente);
        TransactionTemplate transaccion = new TransactionTemplate(transacciones);

        transaccion.executeWithoutResult(tx -> {
            emitir(41);
            try {
                assertFalse(recibe(cliente, 41, 500), "Se envió antes de guardar");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        assertTrue(recibe(cliente, 41, 5000));

        transaccion.executeWithoutResult(tx -> {
            emitir(42);
            tx.setRollbackOnly();
        });
        assertFalse(recibe(cliente, 42, 500));
    }
}
