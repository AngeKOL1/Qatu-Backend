package com.example.Qatu.service.impl;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.Qatu.dto.PaginaResponseDTO;
import com.example.Qatu.dto.VendedorMapaDTO;
import com.example.Qatu.dto.VendedorPerfilDTO;
import com.example.Qatu.dto.VendedorPublicoDTO;
import com.example.Qatu.dto.VendedorRegisterDTO;
import com.example.Qatu.dto.VendedorResponseDTO;
import com.example.Qatu.exception.DuplicateResourceException;
import com.example.Qatu.exception.ModelNotFoundException;
import com.example.Qatu.mapper.UbicacionMapper;
import com.example.Qatu.mapper.VendedorMapper;
import com.example.Qatu.models.Categoria;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.repository.CategoriaRepo;
import com.example.Qatu.repository.UbicacionRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.projection.VendedorMapaProjection;
import com.example.Qatu.service.IVendedorService;
import com.example.Qatu.service.IWebSoketSevice;
import com.example.Qatu.util.GeoUtils;
import com.example.Qatu.util.PaginacionUtils;

import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class VendedorService extends GenericService<Vendedor, Integer> implements IVendedorService {
    private final VendedorMapper mapper;
    private final VendedorRepo repo;
    private final CategoriaRepo categoriaRepo;
    private final PasswordEncoder passwordEncoder;
    private final UbicacionRepo ubicacionRepo;
    private final UbicacionMapper ubicacionMapper;
    private final IWebSoketSevice webSocketService;

    @Override
    protected VendedorRepo getRepo() {
        return repo;
    }

    // Logica para registrar un nuevo vendedor
    @Override
    public Vendedor registrarVendedor(VendedorRegisterDTO dto) {
        // 1. Validar email único
        if (repo.existsByEmail(dto.getEmail())) {
            throw new DuplicateResourceException(DuplicateResourceException.REGISTRO);
        }

        if (!dto.getPassword().equals(dto.getConfirmPassword())) {
            throw new IllegalArgumentException("Las contraseñas no coinciden");
        }

        if (repo.existsByDni(dto.getDni())) {
            throw new DuplicateResourceException(DuplicateResourceException.REGISTRO);
        }

        if (repo.existsByTelefono(dto.getTelefono())) {
            throw new DuplicateResourceException(DuplicateResourceException.REGISTRO);
        }

        // 2. Buscar la categoría
        Categoria categoria = categoriaRepo.findByNombre(dto.getNombreCategoria())
                .orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada"));

        // 3. Mapear el DTO a entidad
        Vendedor vendedor = mapper.toVendedor(
                dto, categoria, passwordEncoder.encode(dto.getPassword()));

        // 4. Guardar
        return repo.save(vendedor);
    }

    @Override
    @Transactional
    public VendedorResponseDTO cambiarVisibilidad(Integer vendedorId, Boolean visible) {

        Vendedor vendedor = repo.findById(vendedorId)
                .orElseThrow(() -> new ModelNotFoundException("Vendedor no encontrado"));

        // Solo un vendedor ACTIVO puede cambiar su visibilidad
        if (vendedor.getEstado() != EstadoVendedor.ACTIVO) {
            throw new IllegalArgumentException(
                    "Tu cuenta aún no está aprobada. No puedes aparecer en el mapa.");
        }

        mapper.cambiarVisible(vendedor, visible);
        Vendedor actualizado = repo.save(vendedor);

        // El pin aparece o se retira del mapa al momento, sin esperar a que se mueva
        if (visible) {
            ubicacionRepo.findFirstByVendedorIdAndActivoTrueOrderByTimestampDesc(vendedorId)
                    .ifPresent(u -> webSocketService.emitirUbicacionActualizada(
                            ubicacionMapper.toEvento(actualizado, u)));
        } else {
            webSocketService.emitirVendedorInactivo(vendedorId);
        }

        return mapper.toResponseDTO(actualizado);
    }

    @Override
    @Transactional
    public void actualizarFcmToken(Integer vendedorId, String fcmToken) {
        Vendedor vendedor = repo.findById(vendedorId)
                .orElseThrow(() -> new ModelNotFoundException("Vendedor no encontrado"));
        if (fcmToken != null) {
            repo.quitarFcmTokenDeOtros(vendedorId, fcmToken);
        }
        mapper.cambiarFcmToken(vendedor, fcmToken);
        repo.save(vendedor);
    }

    @Override
    public PaginaResponseDTO<VendedorMapaDTO> listarVendedoresActivosEnMapa(
            String categoria, int pagina, int tamanio) {

        Pageable pageable = PaginacionUtils.crearPageable(pagina, tamanio);

        // Una sola consulta trae también la categoría y la ubicación
        Page<VendedorMapaProjection> page = categoria == null || categoria.isBlank()
                ? repo.findEnMapa(pageable)
                : repo.findEnMapaByCategoria(categoria, pageable);

        return PaginacionUtils.construir(page.map(this::toMapaDTOConUbicacion));
    }

    @Override
    public PaginaResponseDTO<VendedorResponseDTO> listar(int pagina, int tamanio) {
        Pageable pageable = PaginacionUtils.crearPageable(pagina, tamanio);
        return PaginacionUtils.construir(
                repo.findListado(pageable).map(mapper::desdeProyeccion));
    }

    @Override
    public VendedorPublicoDTO obtenerPublico(Integer vendedorId) {
        return mapper.toPublicoDTO(buscarActivo(vendedorId));
    }

    @Override
    public VendedorPerfilDTO obtenerPerfil(Integer vendedorId, boolean accesoCompleto) {
        Vendedor vendedor = accesoCompleto ? findById(vendedorId) : buscarActivo(vendedorId);
        return toPerfilDTOCompleto(vendedor, accesoCompleto);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private VendedorMapaDTO toMapaDTOConUbicacion(VendedorMapaProjection v) {
        VendedorMapaDTO dto = mapper.toMapaDTO(v);
        dto.setLat(GeoUtils.getLat(v.getCoordenada()));
        dto.setLng(GeoUtils.getLng(v.getCoordenada()));
        return dto;
    }

    private VendedorPerfilDTO toPerfilDTOCompleto(Vendedor v, boolean accesoCompleto) {
        VendedorPerfilDTO dto = mapper.toPerfilDTO(v);

        // Si el vendedor está oculto, su ubicación no se muestra a otros usuarios
        if (accesoCompleto || Boolean.TRUE.equals(v.getVisible())) {
            ubicacionRepo.findFirstByVendedorIdAndActivoTrueOrderByTimestampDesc(v.getId())
                    .ifPresent(u -> {
                        dto.setLat(GeoUtils.getLat(u.getCoordenada()));
                        dto.setLng(GeoUtils.getLng(u.getCoordenada()));
                    });
        }

        return dto;
    }

    // Un vendedor no activo responde igual que uno inexistente
    private Vendedor buscarActivo(Integer vendedorId) {
        return repo.findById(vendedorId)
                .filter(v -> v.getEstado() == EstadoVendedor.ACTIVO)
                .orElseThrow(() -> new ModelNotFoundException("Vendedor no encontrado"));
    }
}
