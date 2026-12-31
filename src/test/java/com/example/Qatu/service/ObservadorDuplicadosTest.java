package com.example.Qatu.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.Qatu.dto.UsuarioObservadorRegisterDTO;
import com.example.Qatu.exception.DuplicateResourceException;
import com.example.Qatu.mapper.UsuarioObservadorMapper;
import com.example.Qatu.repository.UsuarioObservadorRepo;
import com.example.Qatu.service.impl.UsuarioObservadorService;

@ExtendWith(MockitoExtension.class)
class ObservadorDuplicadosTest {

    @Mock private UsuarioObservadorRepo repo;
    @Spy private UsuarioObservadorMapper mapper = Mappers.getMapper(UsuarioObservadorMapper.class);
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks private UsuarioObservadorService service;

    @Test
    @DisplayName("No se registra un observador con DNI o teléfono repetido")
    void registro_duplicado() {
        UsuarioObservadorRegisterDTO dto = new UsuarioObservadorRegisterDTO("Ana", "12345678",
                "ana@email.com", "987654321", "Password1", "Password1");

        when(repo.existsByDni("12345678")).thenReturn(true, false);
        when(repo.existsByTelefono("987654321")).thenReturn(true);

        assertEquals(DuplicateResourceException.REGISTRO, assertThrows(DuplicateResourceException.class,
                () -> service.registrarUsuarioObservador(dto)).getMessage());
        assertEquals(DuplicateResourceException.REGISTRO, assertThrows(DuplicateResourceException.class,
                () -> service.registrarUsuarioObservador(dto)).getMessage());
        verify(repo, never()).save(any());
    }
}
