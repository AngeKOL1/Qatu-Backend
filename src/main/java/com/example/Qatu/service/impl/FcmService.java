package com.example.Qatu.service.impl;

import java.time.Duration;

import org.springframework.stereotype.Service;

import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.Notification;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class FcmService {

    // Firebase aceptó el mensaje, falló el envío o el teléfono ya no existe
    public enum Resultado { ENVIADO, FALLIDO, TOKEN_INVALIDO }

    // Canal de importancia alta que crea la app móvil
    private static final String CANAL = "qatu_channel";
    // Un aviso sobre la ubicación deja de tener sentido si llega muy tarde
    private static final long VIGENCIA_MS = Duration.ofMinutes(30).toMillis();

    // Envía notificación push al dispositivo del vendedor
    public Resultado enviarNotificacion(
            String fcmToken, String titulo, String cuerpo, String tipo) {
        return enviar(fcmToken, mensaje(titulo, cuerpo, tipo));
    }

    public Resultado enviarNotificacionConRuta(
            String fcmToken, String titulo, String cuerpo,
            double latDestino, double lngDestino) {
        return enviar(fcmToken, mensaje(titulo, cuerpo, "RUTA_SUGERIDA")
                .putData("latDestino", String.valueOf(latDestino))
                .putData("lngDestino", String.valueOf(lngDestino)));
    }

    private Message.Builder mensaje(String titulo, String cuerpo, String tipo) {
        return Message.builder()
                .setNotification(Notification.builder()
                        .setTitle(titulo)
                        .setBody(cuerpo)
                        .build())
                .setAndroidConfig(AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH)
                        .setTtl(VIGENCIA_MS)
                        .setNotification(AndroidNotification.builder()
                                .setChannelId(CANAL)
                                .build())
                        .build())
                .putData("tipo", tipo);
    }

    private Resultado enviar(String fcmToken, Message.Builder mensaje) {
        if (fcmToken == null || fcmToken.isBlank()) {
            log.warn("FCM token vacío — no se envió notificación");
            return Resultado.FALLIDO;
        }
        if (FirebaseApp.getApps().isEmpty()) {
            log.debug("Firebase no disponible");
            return Resultado.FALLIDO;
        }

        try {
            String id = FirebaseMessaging.getInstance().send(mensaje.setToken(fcmToken).build());
            log.debug("Notificación FCM enviada — messageId={}", id);
            return Resultado.ENVIADO;
        } catch (FirebaseMessagingException e) {
            log.error("Error enviando FCM: {} {}", e.getMessagingErrorCode(), e.getMessage());
            // El usuario desinstaló la app o el token es de otro proyecto de Firebase
            return e.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED
                    || e.getMessagingErrorCode() == MessagingErrorCode.SENDER_ID_MISMATCH
                            ? Resultado.TOKEN_INVALIDO
                            : Resultado.FALLIDO;
        }
    }
}
