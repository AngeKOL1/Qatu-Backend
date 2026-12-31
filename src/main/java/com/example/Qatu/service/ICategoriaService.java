package com.example.Qatu.service;

import java.util.List;

import com.example.Qatu.dto.CategoriaResponseDTO;
import com.example.Qatu.models.Categoria;

public interface ICategoriaService extends IGenericService<Categoria, Integer> {
    List<CategoriaResponseDTO> listar();
}
