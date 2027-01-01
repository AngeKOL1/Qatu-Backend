package com.example.Qatu.service.impl;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.example.Qatu.dto.PaginaResponseDTO;
import com.example.Qatu.dto.ReporteResponseDTO;
import com.example.Qatu.dto.UltimaUbicacionDTO;
import com.example.Qatu.dto.VendedorResponseDTO;
import com.example.Qatu.exception.ModelNotFoundException;
import com.example.Qatu.mapper.ReporteMapper;
import com.example.Qatu.mapper.VendedorMapper;
import com.example.Qatu.models.Administrador;
import com.example.Qatu.models.Reporte;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.repository.AdministradorRepo;
import com.example.Qatu.repository.ReporteRepo;
import com.example.Qatu.repository.UbicacionRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.projection.ReporteProjection;
import com.example.Qatu.repository.projection.VendedorProjection;
import com.example.Qatu.service.IAdministradorService;
import com.example.Qatu.util.PaginacionUtils;

import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class AdministradorService extends GenericService<Administrador, Integer> implements IAdministradorService {
    private static final Set<String> ESTADOS_REPORTE = Set.of("ABIERTO", "EN_REVISION", "CERRADO");

    private final AdministradorRepo repo;
    private final VendedorRepo vendedorRepo;
    private final VendedorMapper vendedorMapper;
    private final WebSocketService webSocketService;
    private final ReporteMapper reporteMapper;
    private final ReporteRepo reporteRepo;
    private final UbicacionRepo ubicacionRepo;

    @Override
    protected AdministradorRepo getRepo() {
        return repo;
    }

    @Override
    public PaginaResponseDTO<VendedorResponseDTO> listarVendedores(
            EstadoVendedor estado, int pagina, int tamanio) {

        Pageable pageable = PaginacionUtils.crearPageable(pagina, tamanio);

        Page<VendedorProjection> page = estado != null
                ? vendedorRepo.findListadoByEstado(estado, pageable)
                : vendedorRepo.findListado(pageable);

        return PaginacionUtils.construir(
                page.map(vendedorMapper::desdeProyeccion));
    }

    @Override
    public PaginaResponseDTO<UltimaUbicacionDTO> listarSinSenal(int pagina, int tamanio) {
        Pageable pageable = PaginacionUtils.crearPageable(pagina, tamanio);
        return PaginacionUtils.construir(
                vendedorRepo.findSinSenal(pageable).map(vendedorMapper::toUltimaUbicacionDTO));
    }

    @Override
    @Transactional
    public VendedorResponseDTO cambiarEstadoVendedor(Integer vendedorId, EstadoVendedor nuevoEstado) {
        // Validar que el vendedor exista
        Vendedor vendedor = vendedorRepo.findById(vendedorId)
                .orElseThrow(() -> new ModelNotFoundException("Vendedor no encontrado"));

        EstadoVendedor estadoActual = vendedor.getEstado();

        // Validar que el nuevo estado sea diferente al actual

        if (estadoActual == EstadoVendedor.PENDIENTE && nuevoEstado == EstadoVendedor.SUSPENDIDO) {
            throw new IllegalArgumentException("No se puede cambiar de PENDIENTE a SUSPENDIDO");
        }

        vendedorMapper.cambiarEstado(vendedor, nuevoEstado);

        if (nuevoEstado == EstadoVendedor.SUSPENDIDO) {
            vendedorMapper.cambiarVisible(vendedor, false);
            // Deja de ocupar un cupo en las zonas
            ubicacionRepo.desactivarPorVendedor(vendedorId);
            webSocketService.emitirVendedorInactivo(vendedorId);
        }

        Vendedor actualizado = vendedorRepo.save(vendedor);
        return vendedorMapper.toResponseDTO(actualizado);
    }

    @Override
    public PaginaResponseDTO<ReporteResponseDTO> listarReportes(
            String estado, int pagina, int tamanio) {

        Pageable pageable = PaginacionUtils.crearPageable(pagina, tamanio);

        if (estado != null && !ESTADOS_REPORTE.contains(estado)) {
            throw new IllegalArgumentException(
                    "El estado debe ser ABIERTO, EN_REVISION o CERRADO");
        }

        Page<ReporteProjection> page = estado != null
                ? reporteRepo.findListadoByEstado(estado, pageable)
                : reporteRepo.findListado(pageable);

        return PaginacionUtils.construir(
                page.map(reporteMapper::desdeProyeccion));
    }

    @Override
    @Transactional
    public ReporteResponseDTO actualizarReporte(Integer reporteId, String estado, String respuesta) {
        Reporte reporte = reporteRepo.findById(reporteId)
                .orElseThrow(() -> new ModelNotFoundException("Reporte no encontrado"));

        reporteMapper.actualizar(reporte, estado,
                respuesta == null || respuesta.isBlank() ? null : respuesta);
        Reporte actualizado = reporteRepo.save(reporte);
        // Ejecuta @PreUpdate ahora para que la respuesta lleve el updatedAt nuevo
        reporteRepo.flush();

        return reporteMapper.toResponseDTO(actualizado);
    }
}
