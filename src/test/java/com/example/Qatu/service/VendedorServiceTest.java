package com.example.Qatu.service;

import com.example.Qatu.exception.DuplicateResourceException;
import com.example.Qatu.dto.VendedorRegisterDTO;
import com.example.Qatu.mapper.ProductoMapper;
import com.example.Qatu.mapper.VendedorMapper;
import com.example.Qatu.models.Categoria;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.models.enums.Movilidad;
import com.example.Qatu.repository.CategoriaRepo;
import com.example.Qatu.repository.ProductoRepo;
import com.example.Qatu.repository.UbicacionRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.service.impl.VendedorService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VendedorServiceTest {

    // ← UN SOLO mock de VendedorRepo — elimina el duplicado
    @Mock private VendedorRepo repo;
    @Mock private UbicacionRepo ubicacionRepo;
    @Mock private ProductoRepo productoRepo;
    @Spy private ProductoMapper productoMapper = Mappers.getMapper(ProductoMapper.class);
    @Mock private CategoriaRepo categoriaRepo;
    @Spy private VendedorMapper mapper = Mappers.getMapper(VendedorMapper.class);
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks
    private VendedorService vendedorService;

    private VendedorRegisterDTO dto;
    private Categoria categoria;
    private Vendedor vendedor;

    @BeforeEach
    void setUp() {
        categoria = new Categoria();
        categoria.setId(1);
        categoria.setNombre("COMIDA");

        dto = new VendedorRegisterDTO();
        dto.setNombre("AngeloFrutas");
        dto.setEmail("angelo@hotmail.com");
        dto.setPassword("450504504");
        dto.setConfirmPassword("450504504");
        dto.setDni("12345678");
        dto.setTelefono("981234567");
        dto.setDescripcion("Venta de frutas");
        dto.setTipoMovilidad(Movilidad.CARRITO);
        dto.setHorarioInicio(LocalTime.of(7, 0));
        dto.setHorarioFin(LocalTime.of(18, 0));
        dto.setNombreCategoria("COMIDA");

        vendedor = new Vendedor();
        vendedor.setNombre("AngeloFrutas");
        vendedor.setEmail("angelo@hotmail.com");
        vendedor.setPassword("$2a$10$hashedpassword");
        vendedor.setEstado(EstadoVendedor.PENDIENTE);
        vendedor.setCategoria(categoria);
    }

    @Test
    @DisplayName("Registro exitoso de vendedor con datos válidos")
    void registrarVendedor_exitoso() {
        when(repo.existsByEmail(dto.getEmail())).thenReturn(false);
        when(categoriaRepo.findByNombre("COMIDA")).thenReturn(Optional.of(categoria));
        when(passwordEncoder.encode(dto.getPassword())).thenReturn("$2a$10$hashedpassword");
        when(repo.save(any(Vendedor.class))).thenReturn(vendedor);

        Vendedor resultado = vendedorService.registrarVendedor(dto);

        assertNotNull(resultado);
        assertEquals("AngeloFrutas", resultado.getNombre());
        assertEquals("angelo@hotmail.com", resultado.getEmail());
        assertEquals(EstadoVendedor.PENDIENTE, resultado.getEstado());
        assertEquals("COMIDA", resultado.getCategoria().getNombre());

        verify(repo, times(1)).existsByEmail(dto.getEmail());
        verify(categoriaRepo, times(1)).findByNombre("COMIDA");
        verify(passwordEncoder, times(1)).encode(dto.getPassword());
        verify(repo, times(1)).save(any(Vendedor.class));
    }

    @Test
    @DisplayName("Lanza excepción si el email ya está registrado")
    void registrarVendedor_emailDuplicado() {
        when(repo.existsByEmail(dto.getEmail())).thenReturn(true);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> vendedorService.registrarVendedor(dto)
        );

        assertEquals(DuplicateResourceException.REGISTRO, ex.getMessage());
        verify(repo, never()).save(any());
        verify(categoriaRepo, never()).findByNombre(anyString());
    }

    @Test
    @DisplayName("Lanza excepción si la categoría no existe")
    void registrarVendedor_categoriaNoEncontrada() {
        when(repo.existsByEmail(dto.getEmail())).thenReturn(false);
        when(categoriaRepo.findByNombre("COMIDA")).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> vendedorService.registrarVendedor(dto)
        );

        assertEquals("Categoría no encontrada", ex.getMessage());
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("La contraseña se guarda encriptada con BCrypt")
    void registrarVendedor_passwordEncriptada() {
        when(repo.existsByEmail(dto.getEmail())).thenReturn(false);
        when(categoriaRepo.findByNombre("COMIDA")).thenReturn(Optional.of(categoria));
        when(passwordEncoder.encode(dto.getPassword())).thenReturn("$2a$10$hashedpassword");
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        vendedor = vendedorService.registrarVendedor(dto);

        verify(passwordEncoder, times(1)).encode("450504504");
        assertEquals("$2a$10$hashedpassword", vendedor.getPassword());
    }

    @Test
    @DisplayName("El vendedor se crea con estado PENDIENTE")
    void registrarVendedor_estadoPendiente() {
        when(repo.existsByEmail(dto.getEmail())).thenReturn(false);
        when(categoriaRepo.findByNombre("COMIDA")).thenReturn(Optional.of(categoria));
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$hash");
        when(repo.save(any())).thenAnswer(inv -> {
            Vendedor nuevo = inv.getArgument(0);
            nuevo.prePersist(); // lo hace JPA al guardar
            return nuevo;
        });

        Vendedor resultado = vendedorService.registrarVendedor(dto);

        assertEquals(EstadoVendedor.PENDIENTE, resultado.getEstado());
    }
}