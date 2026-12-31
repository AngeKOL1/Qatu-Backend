package com.example.Qatu.config;

import org.mapstruct.factory.Mappers;
import com.example.Qatu.mapper.AdministradorMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.example.Qatu.models.Administrador;
import com.example.Qatu.repository.AdministradorRepo;

class PrimerAdministradorTest {

    private final AdministradorRepo repo = mock(AdministradorRepo.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    private void ejecutar(String email, String password) {
        new PrimerAdministrador(repo, encoder,
                Mappers.getMapper(AdministradorMapper.class), email, password).run(null);
    }

    @Test
    void creaElAdministradorConLaClaveCifrada() {
        ejecutar(" admin@t.test ", "Password1");

        ArgumentCaptor<Administrador> admin = ArgumentCaptor.forClass(Administrador.class);
        verify(repo).save(admin.capture());
        assertEquals("admin@t.test", admin.getValue().getEmail());
        assertTrue(encoder.matches("Password1", admin.getValue().getPassword()));
    }

    @Test
    void noCambiaNadaSiYaHayUnAdministrador() {
        when(repo.count()).thenReturn(1L);
        ejecutar("otro@t.test", "Password1");
        verify(repo, never()).save(any());
    }

    @Test
    void sinDatosNoHaceNada() {
        ejecutar("", "");
        verifyNoInteractions(repo);
    }

    @ParameterizedTest
    @CsvSource({ "admin@t.test,corta", "admin@t.test,''", "'',Password1", "sin-arroba,Password1" })
    void rechazaDatosIncompletosSinMostrarLaClave(String email, String password) {
        var e = assertThrows(IllegalStateException.class, () -> ejecutar(email, password));
        assertFalse(e.getMessage().contains("Password1"));
        verify(repo, never()).save(any());
    }
}
