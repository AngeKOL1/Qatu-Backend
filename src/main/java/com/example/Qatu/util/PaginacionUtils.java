package com.example.Qatu.util;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.example.Qatu.dto.PaginaResponseDTO;

// PaginacionUtils.java
public class PaginacionUtils {

    public static final int TAMANIO_MAXIMO = 100;

    // Limita el tamaño para que nadie pida toda la tabla en una sola página
    public static Pageable crearPageable(int pagina, int tamanio, Sort orden) {
        return PageRequest.of(pagina, Math.min(tamanio, TAMANIO_MAXIMO), orden);
    }

    public static <T> PaginaResponseDTO<T> construir(Page<T> page) {
        return PaginaResponseDTO.<T>builder()
            .contenido(page.getContent())
            .paginaActual(page.getNumber())
            .totalPaginas(page.getTotalPages())
            .totalElementos(page.getTotalElements())
            .tamanioPagina(page.getSize())
            .esUltima(page.isLast())
            .esPrimera(page.isFirst())
            .build();
    }
}