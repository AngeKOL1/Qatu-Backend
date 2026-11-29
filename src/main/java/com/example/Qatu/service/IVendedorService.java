package com.example.Qatu.service;

import java.util.List;

import com.example.Qatu.dto.PaginaResponseDTO;
import com.example.Qatu.dto.VendedorMapaDTO;
import com.example.Qatu.dto.VendedorPerfilDTO;
import com.example.Qatu.dto.VendedorPublicoDTO;
import com.example.Qatu.dto.VendedorRegisterDTO;
import com.example.Qatu.dto.VendedorResponseDTO;
import com.example.Qatu.models.Vendedor;

public interface IVendedorService extends IGenericService<Vendedor, Integer> {
    // Métodos específicos para Vendedor
    Vendedor registrarVendedor(VendedorRegisterDTO dto);

    VendedorResponseDTO cambiarVisibilidad(Integer vendedorId, Boolean visible);

    void actualizarFcmToken(Integer vendedorId, String fcmToken);

    PaginaResponseDTO<VendedorMapaDTO> listarVendedoresActivosEnMapa(
            String categoria, int pagina, int tamanio);

    // Listado con datos de contacto: solo para el admin
    List<VendedorResponseDTO> listarTodos();

    // Datos públicos, solo de vendedores activos
    VendedorPublicoDTO obtenerPublico(Integer vendedorId);

    // accesoCompleto: true para el admin y el propio vendedor
    VendedorPerfilDTO obtenerPerfil(Integer vendedorId, boolean accesoCompleto);
}
