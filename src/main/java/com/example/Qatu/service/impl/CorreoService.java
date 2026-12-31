package com.example.Qatu.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

// Correos de Qatu. La cuenta que envía se define en el .env
@Service
public class CorreoService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm");

    private final JavaMailSender mailSender;
    private final String usuario;
    private final String remitente;

    public CorreoService(JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String usuario,
            @Value("${qatu.correo.remitente:}") String remitente) {
        this.mailSender = mailSender;
        this.usuario = usuario.trim();
        this.remitente = remitente.isBlank() ? this.usuario : remitente.trim();
    }

    public boolean estaConfigurado() {
        return !usuario.isEmpty();
    }

    public void enviarCodigo(String email, String nombre, String codigo, long minutos) {
        enviar(email, "Tu código para cambiar tu contraseña de Qatu", nombre,
                "Escribe este código en Qatu para crear una contraseña nueva:",
                codigo,
                "Vence en " + minutos + " minutos y solo sirve una vez. "
                        + "Si no lo pediste, no hagas nada: tu contraseña sigue igual.");
    }

    public void avisarCambio(String email, String nombre, LocalDateTime cuando) {
        enviar(email, "Tu contraseña de Qatu cambió", nombre,
                "Tu contraseña se cambió el " + cuando.format(FECHA)
                        + " y se cerraron las demás sesiones.",
                "",
                "Si no fuiste tú, pide un código nuevo en Qatu y avisa a un administrador.");
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private void enviar(String email, String asunto, String nombre,
            String texto, String destacado, String pie) {
        String plano = String.join("\n\n", "Hola, " + nombre + ":", texto, destacado, pie, "Qatu")
                .replaceAll("\n{3,}", "\n\n");
        String html = """
                <div style="font-family:Arial,sans-serif;font-size:16px;line-height:1.5;color:#1B2A42;max-width:480px">
                <p>Hola, %s:</p><p>%s</p>%s<p>%s</p><p>Qatu</p></div>
                """.formatted(
                HtmlUtils.htmlEscape(nombre), texto,
                destacado.isEmpty() ? "" : "<p style=\"font-size:34px;font-weight:bold;letter-spacing:6px\">"
                        + destacado + "</p>",
                pie);
        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, true, StandardCharsets.UTF_8.name());
            helper.setFrom(remitente, "Qatu");
            helper.setTo(email);
            helper.setSubject(asunto);
            helper.setText(plano, html);
            mailSender.send(mensaje);
        } catch (MessagingException | java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException("No se pudo preparar el correo", e);
        }
    }
}
