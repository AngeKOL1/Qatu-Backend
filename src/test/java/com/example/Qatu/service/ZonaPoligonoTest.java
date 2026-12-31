package com.example.Qatu.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.Qatu.dto.ZonaRequestDTO;
import com.example.Qatu.mapper.ZonaMapper;
import com.example.Qatu.models.Administrador;
import com.example.Qatu.models.Zona;
import com.example.Qatu.repository.AdministradorRepo;
import com.example.Qatu.repository.ZonaRepo;
import com.example.Qatu.service.impl.WebSocketService;
import com.example.Qatu.service.impl.ZonaService;

@ExtendWith(MockitoExtension.class)
class ZonaPoligonoTest {

    @Mock private ZonaRepo repo;
    @Spy private ZonaMapper mapper = Mappers.getMapper(ZonaMapper.class);
    @Mock private AdministradorRepo administradorRepo;
    @Mock private WebSocketService webSocketService;

    @InjectMocks private ZonaService service;

    @Test
    @DisplayName("No se crea ni actualiza una zona cuyos lados se cruzan o que no tiene área")
    void poligonoInvalido() {
        when(administradorRepo.findById(1)).thenReturn(Optional.of(new Administrador()));
        when(repo.findById(1)).thenReturn(Optional.of(new Zona()));

        List<Double> inicio = List.of(0.0, 0.0);
        List<List<Double>> cruzado = List.of(inicio, List.of(1.0, 1.0),
                List.of(1.0, 0.0), List.of(0.0, 1.0), inicio);
        List<List<Double>> sinArea = List.of(inicio, List.of(1.0, 0.0),
                List.of(2.0, 0.0), inicio);

        for (List<List<Double>> coordenadas : List.of(cruzado, sinArea)) {
            ZonaRequestDTO dto = new ZonaRequestDTO();
            dto.setCoordenadas(coordenadas);
            assertThrows(IllegalArgumentException.class, () -> service.crearZona(dto, 1));
            assertThrows(IllegalArgumentException.class, () -> service.actualizarZona(1, dto));
        }

        verify(repo, never()).save(any());
        verifyNoInteractions(webSocketService);
    }
}
