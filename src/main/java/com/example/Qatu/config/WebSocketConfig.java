package com.example.Qatu.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

import com.example.Qatu.security.WebSecurityConfig;
import com.example.Qatu.security.websocket.SesionesWebSocket;
import com.example.Qatu.security.websocket.StompErrorHandler;
import com.example.Qatu.security.websocket.StompSeguridadInterceptor;

import lombok.RequiredArgsConstructor;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompSeguridadInterceptor seguridadInterceptor;
    private final StompErrorHandler errorHandler;
    private final SesionesWebSocket sesiones;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Prefijo para los canales de suscripción (cliente escucha aquí)
        registry.enableSimpleBroker("/topic");
    }

    // Valida el token y limita lo que pueden hacer los clientes
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(seguridadInterceptor);
    }

    // Permite cerrar las conexiones que dejan de ser válidas
    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.addDecoratorFactory(sesiones);
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        String[] origenes = WebSecurityConfig.ORIGENES_PERMITIDOS.toArray(String[]::new);

        registry.setErrorHandler(errorHandler);

        // Con SockJS (para Flutter/React en producción)
        registry.addEndpoint("/ws/mapa")
                .setAllowedOrigins(origenes)
                .withSockJS();

        // Sin SockJS (para pruebas con Postman)
        registry.addEndpoint("/ws/mapa-native")
                .setAllowedOrigins(origenes);
    }
}
