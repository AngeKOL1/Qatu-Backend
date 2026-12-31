package com.example.Qatu.util;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.example.Qatu.dto.PaginaResponseDTO;

// PaginacionUtils.java
public class PaginacionUtils {

    public static final int TAMANIO_MAXIMO = 100;

    // Limita el tamaño para que nadie pida toda la tabla en una sola página
    public static Pageable crearPageable(int pagina, int tamanio) {
        if (pagina < 0) {
            throw new IllegalArgumentException("La página no puede ser negativa");
        }
        if (tamanio < 1) {
            throw new IllegalArgumentException("El tamaño de página debe ser mayor a 0");
        }
        int limite = Math.min(tamanio, TAMANIO_MAXIMO);
        // Hibernate guarda la posición inicial en un int
        if ((long) pagina * limite > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("El número de página es demasiado grande");
        }
        return PageRequest.of(pagina, limite);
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