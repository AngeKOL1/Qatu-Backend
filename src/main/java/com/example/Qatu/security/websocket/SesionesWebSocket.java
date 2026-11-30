package com.example.Qatu.security.websocket;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.handler.WebSocketHandlerDecoratorFactory;

import com.example.Qatu.security.CuentaAutenticada;

import lombok.extern.slf4j.Slf4j;

// Conexiones abiertas y la cuenta que se validó en el CONNECT de cada una.
// Guarda la cuenta, no el token.
@Component
@Slf4j
public class SesionesWebSocket implements WebSocketHandlerDecoratorFactory {

    private final Map<String, WebSocketSession> abiertas = new ConcurrentHashMap<>();
    private final Map<String, CuentaAutenticada> autenticadas = new ConcurrentHashMap<>();

    @Override
    public WebSocketHandler decorate(WebSocketHandler handler) {
        return new WebSocketHandlerDecorator(handler) {

            @Override
            public void afterConnectionEstablished(WebSocketSession session) throws Exception {
                abiertas.put(session.getId(), session);
                super.afterConnectionEstablished(session);
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session, CloseStatus estado)
                    throws Exception {
                try {
                    super.afterConnectionClosed(session, estado);
                } finally {
                    abiertas.remove(session.getId());
                    autenticadas.remove(session.getId());
                }
            }
        };
    }

    // false si la conexión ya tenía una cuenta o se cerró mientras se validaba
    public boolean registrar(String sesionId, CuentaAutenticada cuenta) {
        if (autenticadas.putIfAbsent(sesionId, cuenta) != null) {
            return false;
        }
        if (!abiertas.containsKey(sesionId)) {
            autenticadas.remove(sesionId);
            return false;
        }
        return true;
    }

    public boolean estaAutenticada(String sesionId) {
        CuentaAutenticada cuenta = autenticadas.get(sesionId);
        return cuenta != null && !cuenta.estaVencida();
    }

    public Map<String, CuentaAutenticada> obtenerAutenticadas() {
        return Map.copyOf(autenticadas);
    }

    // Si falla, la conexión sigue registrada y se reintenta en la próxima revisión
    public void cerrar(String sesionId) {
        WebSocketSession session = abiertas.get(sesionId);
        if (session == null) {
            return;
        }
        try {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Sesión no válida"));
        } catch (IOException | RuntimeException e) {
            log.warn("No se pudo cerrar la conexión WebSocket {}", sesionId, e);
        }
    }
}
