package com.example.Qatu.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.example.Qatu.dto.CongestionEventDTO;
import com.example.Qatu.dto.UbicacionEventDTO;
import com.example.Qatu.dto.ZonaEventDTO;
import com.example.Qatu.dto.ZonaResponseDTO;
import com.example.Qatu.service.IWebSoketSevice;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebSocketService implements IWebSoketSevice {

    private final SimpMessagingTemplate messagingTemplate;

    @Override
    // Emite la nueva posición del vendedor a todos los clientes del mapa
    public void emitirUbicacionActualizada(UbicacionEventDTO evento) {
        // Sin coordenadas: la ubicación de los vendedores no debe quedar en los logs
        log.debug("WS → UBICACION_ACTUALIZADA vendedor={}", evento.getVendedorId());

        enviarTrasGuardar("/topic/mapa/ubicaciones", evento);
    }

    // Emite el cambio de nivel de congestión de una zona
    @Override
    public void emitirCongestion(CongestionEventDTO evento) {
        log.debug("WS → ZONA_CONGESTIONADA nivel={}", evento.getNivel());

        enviarTrasGuardar("/topic/mapa/congestion", evento);
    }

    // Emite cuando el vendedor se desconecta (pin desaparece del mapa)
    @Override
    public void emitirVendedorInactivo(Integer vendedorId) {
        log.debug("WS → VENDEDOR_INACTIVO vendedorId={}", vendedorId);

        UbicacionEventDTO evento = UbicacionEventDTO.builder()
                .evento("VENDEDOR_INACTIVO")
                .vendedorId(vendedorId)
                .visible(false)
                .timestamp(java.time.LocalDateTime.now())
                .build();

        enviarTrasGuardar("/topic/mapa/ubicaciones", evento);
    }

    @Override
    public void emitirZona(String evento, ZonaResponseDTO zona) {
        log.debug("WS → {} id={} tipo={}", evento, zona.getId(), zona.getTipoZona());
        enviarTrasGuardar("/topic/mapa/zonas",
                new ZonaEventDTO(evento, zona, java.time.LocalDateTime.now()));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    // Dentro de una transacción, espera a que se confirme: si falla, no se envía nada
    private void enviarTrasGuardar(String canal, Object evento) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            messagingTemplate.convertAndSend(canal, evento);
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            messagingTemplate.convertAndSend(canal, evento);
                        } catch (RuntimeException e) {
                            // Los datos ya se guardaron: la petición no debe fallar
                            log.error("No se pudo enviar el evento a {}", canal, e);
                        }
                    }
                });
    }
}
