package com.example.Qatu.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.Qatu.dto.VendedorPerfilDTO;
import com.example.Qatu.dto.VendedorRegisterDTO;
import com.example.Qatu.exception.DuplicateResourceException;
import com.example.Qatu.exception.ModelNotFoundException;
import com.example.Qatu.mapper.VendedorMapper;
import com.example.Qatu.models.Ubicacion;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.repository.CategoriaRepo;
import com.example.Qatu.repository.UbicacionRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.service.impl.VendedorService;
import com.example.Qatu.util.GeoUtils;

@ExtendWith(MockitoExtension.class)
class VendedorPrivacidadTest {

    @Mock private VendedorRepo repo;
    @Mock private CategoriaRepo categoriaRepo;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private UbicacionRepo ubicacionRepo;
    @Mock private IWebSoketSevice webSocketService;

    private VendedorService service;
    private Vendedor vendedor;

    @BeforeEach
    void setUp() {
        service = new VendedorService(Mappers.getMapper(VendedorMapper.class),
                repo, categoriaRepo, passwordEncoder, ubicacionRepo, null, webSocketService);

        vendedor = new Vendedor();
        vendedor.setId(1);
        vendedor.setNombre("Carlos");
        vendedor.setEstado(EstadoVendedor.ACTIVO);
        vendedor.setVisible(false);
    }

    private void conUbicacion() {
        Ubicacion ubicacion = new Ubicacion();
        ubicacion.setCoordenada(GeoUtils.crearPunto(-7.16, -78.5));
        when(ubicacionRepo.findFirstByVendedorIdAndActivoTrueOrderByTimestampDesc(1)).thenReturn(Optional.of(ubicacion));
    }

    @Test
    @DisplayName("El perfil de un vendedor oculto no muestra su ubicación a otros usuarios")
    void perfil_oculto() {
        when(repo.findById(1)).thenReturn(Optional.of(vendedor));

        VendedorPerfilDTO perfil = service.obtenerPerfil(1, false);

        assertNull(perfil.getLat());
        assertNull(perfil.getLng());
        verifyNoInteractions(ubicacionRepo);
    }

    @Test
    @DisplayName("El perfil de un vendedor visible muestra su ubicación")
    void perfil_visible() {
        vendedor.setVisible(true);
        when(repo.findById(1)).thenReturn(Optional.of(vendedor));
        conUbicacion();

        assertEquals(-7.16, service.obtenerPerfil(1, false).getLat());
    }

    @Test
    @DisplayName("Con acceso completo se ve el perfil aunque esté pendiente y oculto")
    void perfil_accesoCompleto() {
        vendedor.setEstado(EstadoVendedor.PENDIENTE);
        when(repo.findById(1)).thenReturn(Optional.of(vendedor));
        conUbicacion();

        assertEquals(-78.5, service.obtenerPerfil(1, true).getLng());
    }

    @ParameterizedTest
    @EnumSource(value = EstadoVendedor.class, names = { "PENDIENTE", "SUSPENDIDO" })
    @DisplayName("Un vendedor no activo no aparece para otros usuarios")
    void noActivo(EstadoVendedor estado) {
        vendedor.setEstado(estado);
        when(repo.findById(1)).thenReturn(Optional.of(vendedor));

        assertThrows(ModelNotFoundException.class, () -> service.obtenerPublico(1));
        assertThrows(ModelNotFoundException.class, () -> service.obtenerPerfil(1, false));
    }

    @Test
    @DisplayName("No se registra un vendedor con DNI o teléfono repetido")
    void registro_duplicado() {
        VendedorRegisterDTO dto = new VendedorRegisterDTO();
        dto.setPassword("Password1");
        dto.setConfirmPassword("Password1");
        dto.setDni("12345678");
        dto.setTelefono("987654321");

        when(repo.existsByDni("12345678")).thenReturn(true, false);
        when(repo.existsByTelefono("987654321")).thenReturn(true);

        assertEquals(DuplicateResourceException.REGISTRO, assertThrows(DuplicateResourceException.class,
                () -> service.registrarVendedor(dto)).getMessage());
        assertEquals(DuplicateResourceException.REGISTRO, assertThrows(DuplicateResourceException.class,
                () -> service.registrarVendedor(dto)).getMessage());
        verify(repo, never()).save(any());
    }
}
