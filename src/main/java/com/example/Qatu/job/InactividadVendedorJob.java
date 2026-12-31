package com.example.Qatu.job;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.Qatu.repository.UbicacionRepo;
import com.example.Qatu.service.IWebSoketSevice;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class InactividadVendedorJob {

    private final UbicacionRepo ubicacionRepo;
    private final IWebSoketSevice webSoketSevice;

    // Se ejecuta cada 5 minutos
    @Scheduled(fixedRate = 300000)
    @Transactional
    public void marcarVendedoresInactivos() {

        LocalDateTime limite = LocalDateTime.now().minusMinutes(10);

        // Se consulta antes de desactivar; incluye a vendedores suspendidos
        List<Integer> vendedores = ubicacionRepo.findVendedoresSinUbicacionReciente(limite);

        ubicacionRepo.desactivarVencidas(limite);

        vendedores.forEach(vendedorId -> {
            webSoketSevice.emitirVendedorInactivo(vendedorId);
            log.debug("Vendedor {} marcado inactivo por falta de GPS", vendedorId);
        });
    }
}
