package com.example.Qatu.service;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalTime;
import java.util.Properties;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.example.Qatu.job.InactividadVendedorJob;
import com.example.Qatu.models.Administrador;
import com.example.Qatu.models.Categoria;
import com.example.Qatu.models.UsuarioObservador;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoObservador;
import com.example.Qatu.models.enums.Movilidad;
import com.example.Qatu.repository.AdministradorRepo;
import com.example.Qatu.repository.CategoriaRepo;
import com.example.Qatu.repository.UsuarioObservadorRepo;
import com.example.Qatu.repository.VendedorRepo;

import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

// Recorre la API completa con una base en memoria. El correo es simulado
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:recuperacion;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.defer-datasource-initialization=true",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:geo-h2.sql",
        "spring.mail.username=qatu@prueba.test"
})
@AutoConfigureMockMvc
class RecuperacionTest {

    private static final String CODIGO = "/api/auth/recuperacion/codigo";
    private static final String CONTRASENA = "/api/auth/recuperacion/contrasena";
    private static final String NUEVA = "Nueva-clave1";
    private static int contador = 100;

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate sql;
    @Autowired private PasswordEncoder encoder;
    @Autowired private VendedorRepo vendedorRepo;
    @Autowired private UsuarioObservadorRepo observadorRepo;
    @Autowired private AdministradorRepo administradorRepo;
    @Autowired private CategoriaRepo categoriaRepo;
    @Autowired @Qualifier("correoExecutor") private ThreadPoolTaskExecutor correoExecutor;
    @MockitoBean private JavaMailSender mailSender;
    @MockitoBean private InactividadVendedorJob job;

    private record Correo(String para, String asunto, String texto) {
    }

    private final BlockingQueue<Correo> correos = new LinkedBlockingQueue<>();
    // Una IP y unas cuentas distintas por prueba, para no compartir los límites
    private int n;
    private Vendedor vendedor;
    private UsuarioObservador observador;
    private Administrador admin;

    // Un correo pendiente usaría el simulador mientras la prueba siguiente lo configura
    @AfterEach
    void esperarEnvios() throws InterruptedException {
        ThreadPoolExecutor hilos = correoExecutor.getThreadPoolExecutor();
        for (int i = 0; hilos.getCompletedTaskCount() < hilos.getTaskCount(); i++) {
            assertTrue(i < 400, "Quedaron correos sin enviar");
            Thread.sleep(20);
        }
    }

    @BeforeEach
    void setUp() {
        n = ++contador;
        when(mailSender.createMimeMessage())
                .thenAnswer(i -> new MimeMessage(Session.getInstance(new Properties())));
        doAnswer(i -> correos.add(leer(i.getArgument(0)))).when(mailSender).send(any(MimeMessage.class));

        Categoria categoria = new Categoria();
        categoria.setNombre("COMIDA");
        String clave = encoder.encode("Antigua-1");

        vendedor = new Vendedor();
        vendedor.setNombre("Rosa <b>");
        vendedor.setEmail("Rosa" + n + "@qatu.test");
        vendedor.setPassword(clave);
        vendedor.setDni(String.format("%08d", n));
        vendedor.setTelefono(String.format("%09d", n));
        vendedor.setTipoMovilidad(Movilidad.FIJO);
        vendedor.setHorarioInicio(LocalTime.of(8, 0));
        vendedor.setHorarioFin(LocalTime.of(18, 0));
        vendedor.setCategoria(categoriaRepo.save(categoria));
        vendedor.setFcmToken("telefono-" + n);
        vendedorRepo.save(vendedor);

        observador = new UsuarioObservador();
        observador.setNombre("Luis");
        observador.setEmail("luis" + n + "@qatu.test");
        observador.setPassword(clave);
        observador.setDni(String.format("%08d", n)); // la misma persona
        observador.setTelefono(String.format("%09d", n));
        observadorRepo.save(observador);

        admin = new Administrador();
        admin.setNombre("Admin");
        admin.setEmail("admin" + n + "@qatu.test");
        admin.setPassword(clave);
        administradorRepo.save(admin);
    }

    // ══ Ayudas ════════════════════════════════════════════════════════════════

    private static Correo leer(MimeMessage mensaje) throws Exception {
        mensaje.saveChanges();
        return new Correo(mensaje.getRecipients(Message.RecipientType.TO)[0].toString(),
                mensaje.getSubject(), texto(mensaje.getContent()));
    }

    private static String texto(Object contenido) throws Exception {
        if (!(contenido instanceof MimeMultipart partes)) {
            return contenido.toString();
        }
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < partes.getCount(); i++) {
            texto.append(texto(partes.getBodyPart(i).getContent())).append('\n');
        }
        return texto.toString();
    }

    private ResultActions enviar(String ruta, String json) throws Exception {
        return enviar(ruta, json, null);
    }

    private ResultActions enviar(String ruta, String json, String token) throws Exception {
        var peticion = post(ruta).contentType(MediaType.APPLICATION_JSON).content(json)
                .with(r -> {
                    r.setRemoteAddr("10.0.0." + n);
                    return r;
                });
        return mvc.perform(token == null ? peticion : peticion.header("Authorization", "Bearer " + token));
    }

    private ResultActions pedirCodigo(String email) throws Exception {
        return enviar(CODIGO, "{\"email\":\"" + email + "\"}");
    }

    private ResultActions cambiar(String email, String codigo) throws Exception {
        return enviar(CONTRASENA, """
                {"email":"%s","codigo":"%s","password":"%s"}""".formatted(email, codigo, NUEVA));
    }

    private String entrar(String email, String password) throws Exception {
        String cuerpo = enviar("/api/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return token(cuerpo);
    }

    private static String token(String cuerpo) {
        return buscar("\"token\":\"([^\"]+)\"", cuerpo);
    }

    private static String buscar(String patron, String texto) {
        Matcher m = Pattern.compile(patron).matcher(texto);
        assertTrue(m.find(), () -> "No se encontró " + patron);
        return m.group(1);
    }

    private Correo recibido() throws InterruptedException {
        // Puede llegar tarde un aviso de la prueba anterior: se salta
        Correo correo;
        do {
            correo = correos.poll(8, TimeUnit.SECONDS);
            assertNotNull(correo, "No llegó el correo");
        } while (!correo.para().contains(n + "@"));
        return correo;
    }

    private String codigoRecibido() throws InterruptedException {
        return buscar("(?m)^([0-9]{6})\\s*$", recibido().texto());
    }

    private static String otro(String codigo) {
        return codigo.equals("000000") ? "000001" : "000000";
    }

    // ══ Por correo ════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Con el código del correo se cambia la contraseña y se entra directamente")
    void porCorreo() throws Exception {
        String anterior = entrar(vendedor.getEmail(), "Antigua-1");

        // Sin distinguir mayúsculas ni revelar datos de la cuenta
        pedirCodigo(vendedor.getEmail().toUpperCase())
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.mensaje").value(containsString("Si el correo está registrado")));
        Correo correo = recibido();
        assertEquals(vendedor.getEmail(), correo.para());
        assertTrue(correo.texto().contains("Rosa &lt;b&gt;"), "El nombre va escapado en el HTML");
        String codigo = buscar("(?m)^([0-9]{6})\\s*$", correo.texto());

        assertFalse(sql.queryForObject("SELECT codigo_hash FROM codigos_recuperacion WHERE rol = 'VENDEDOR' "
                + "AND cuenta_id = ?", String.class, vendedor.getId()).contains(codigo));

        String sesion = token(cambiar(vendedor.getEmail(), codigo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("VENDEDOR"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn().getResponse().getContentAsString());

        // La sesión nueva funciona; la anterior y la contraseña antigua ya no
        mvc.perform(get("/api/vendedores/" + vendedor.getId()).header("Authorization", "Bearer " + sesion))
                .andExpect(status().isOk());
        mvc.perform(get("/api/vendedores/" + vendedor.getId()).header("Authorization", "Bearer " + anterior))
                .andExpect(status().isUnauthorized());
        enviar("/api/auth/login", "{\"email\":\"" + vendedor.getEmail() + "\",\"password\":\"Antigua-1\"}")
                .andExpect(status().isUnauthorized());
        entrar(vendedor.getEmail(), NUEVA);

        Correo aviso = recibido();
        assertEquals("Tu contraseña de Qatu cambió", aviso.asunto());
        assertFalse(aviso.texto().contains(NUEVA));
        assertNull(vendedorRepo.findById(vendedor.getId()).orElseThrow().getFcmToken());

        // Un solo uso
        cambiar(vendedor.getEmail(), codigo).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Funciona también para observadores y administradores")
    void otrosRoles() throws Exception {
        for (String email : new String[] { observador.getEmail(), admin.getEmail() }) {
            pedirCodigo(email).andExpect(status().isAccepted());
            cambiar(email, codigoRecibido()).andExpect(status().isOk());
            recibido(); // aviso del cambio
            entrar(email, NUEVA);
        }
    }

    @Test
    @DisplayName("Una cuenta que no existe o está bloqueada recibe la misma respuesta, sin correo")
    void noRevelaCuentas() throws Exception {
        observador.setEstado(EstadoObservador.BLOQUEADO);
        observadorRepo.save(observador);

        String esperado = pedirCodigo(vendedor.getEmail()).andReturn().getResponse().getContentAsString();
        String codigo = codigoRecibido();
        for (String email : new String[] { "nadie" + n + "@qatu.test", observador.getEmail() }) {
            pedirCodigo(email).andExpect(status().isAccepted()).andExpect(content().json(esperado));
            cambiar(email, codigo).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("El código no es correcto o ya venció")));
        }
        Thread.sleep(500);
        assertTrue(correos.stream().noneMatch(c -> c.para().contains(n + "@")));
    }

    @Test
    @DisplayName("El código se anula tras 5 intentos fallidos")
    void maximoDeIntentos() throws Exception {
        pedirCodigo(vendedor.getEmail());
        String codigo = codigoRecibido();
        for (int i = 0; i < 5; i++) {
            cambiar(vendedor.getEmail(), otro(codigo)).andExpect(status().isBadRequest());
        }
        cambiar(vendedor.getEmail(), codigo).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Un código vencido o reemplazado por otro ya no sirve")
    void vencidoOReemplazado() throws Exception {
        pedirCodigo(vendedor.getEmail());
        String primero = codigoRecibido();
        pedirCodigo(vendedor.getEmail());
        String segundo = codigoRecibido();
        if (!primero.equals(segundo)) {
            cambiar(vendedor.getEmail(), primero).andExpect(status().isBadRequest());
        }

        sql.update("UPDATE codigos_recuperacion SET vence_en = creado_en WHERE rol = 'VENDEDOR' AND cuenta_id = ?",
                vendedor.getId());
        cambiar(vendedor.getEmail(), segundo).andExpect(status().isBadRequest());
        entrar(vendedor.getEmail(), "Antigua-1");
    }

    @Test
    @DisplayName("Cada correo puede pedir 3 códigos por hora, exista o no la cuenta")
    void limiteDeSolicitudes() throws Exception {
        for (String email : new String[] { vendedor.getEmail(), "nadie" + n + "@qatu.test" }) {
            for (int i = 0; i < 3; i++) {
                pedirCodigo(email).andExpect(status().isAccepted());
            }
            pedirCodigo(email.toUpperCase()).andExpect(status().isTooManyRequests())
                    .andExpect(header().exists("Retry-After"));
        }
    }

    @Test
    @DisplayName("Una contraseña corta se rechaza sin gastar intentos del código")
    void contrasenaNoValida() throws Exception {
        pedirCodigo(vendedor.getEmail());
        String codigo = codigoRecibido();
        enviar(CONTRASENA, """
                {"email":"%s","codigo":"12","password":"corta"}""".formatted(vendedor.getEmail()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.codigo").value("El código debe tener 6 números"))
                .andExpect(jsonPath("$.campos.password").value("La contraseña debe tener mínimo 8 caracteres"));
        cambiar(vendedor.getEmail(), codigo).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Si el servidor de correo falla, la persona recibe la respuesta normal")
    void correoCaido() throws Exception {
        doThrow(new MailSendException("caído")).when(mailSender).send(any(MimeMessage.class));
        pedirCodigo(vendedor.getEmail()).andExpect(status().isAccepted());
    }

    // ══ Con el administrador ══════════════════════════════════════════════════

    @Test
    @DisplayName("El administrador busca por DNI y genera un código que queda registrado a su nombre")
    void conAdministrador() throws Exception {
        String sesion = entrar(admin.getEmail(), "Antigua-1");
        enviar("/api/admin/recuperacion/buscar", "{\"dni\":\"" + vendedor.getDni() + "\"}", sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].rol").value("VENDEDOR"))
                .andExpect(jsonPath("$[0].email").value(vendedor.getEmail()))
                .andExpect(jsonPath("$[0].password").doesNotExist())
                .andExpect(jsonPath("$[1].rol").value("USUARIO_OBSERVADOR"));

        String cuerpo = enviar("/api/admin/recuperacion/codigo",
                "{\"rol\":\"VENDEDOR\",\"id\":" + vendedor.getId() + "}", sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.venceEn").exists())
                .andReturn().getResponse().getContentAsString();
        assertEquals(admin.getId(), sql.queryForObject(
                "SELECT administrador_id FROM codigos_recuperacion WHERE rol = 'VENDEDOR' AND cuenta_id = ?",
                Integer.class, vendedor.getId()));

        cambiar(vendedor.getEmail(), buscar("\"codigo\":\"([0-9]{6})\"", cuerpo)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Solo un administrador puede generar códigos, y nunca para otro administrador")
    void permisosDelAdministrador() throws Exception {
        String json = "{\"rol\":\"VENDEDOR\",\"id\":" + vendedor.getId() + "}";
        enviar("/api/admin/recuperacion/codigo", json).andExpect(status().isUnauthorized());
        enviar("/api/admin/recuperacion/codigo", json, entrar(vendedor.getEmail(), "Antigua-1"))
                .andExpect(status().isForbidden());

        String sesion = entrar(admin.getEmail(), "Antigua-1");
        enviar("/api/admin/recuperacion/codigo", "{\"rol\":\"ADMIN\",\"id\":" + admin.getId() + "}", sesion)
                .andExpect(status().isForbidden());
        enviar("/api/admin/recuperacion/codigo", "{\"rol\":\"VENDEDOR\",\"id\":999999}", sesion)
                .andExpect(status().isNotFound());
        enviar("/api/admin/recuperacion/buscar", "{\"dni\":\"abc\"}", sesion)
                .andExpect(status().isBadRequest());
    }
}
