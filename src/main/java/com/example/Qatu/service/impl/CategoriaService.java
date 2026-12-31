package com.example.Qatu.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.Qatu.dto.CategoriaResponseDTO;
import com.example.Qatu.models.Categoria;
import com.example.Qatu.repository.CategoriaRepo;
import com.example.Qatu.service.ICategoriaService;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class CategoriaService extends GenericService<Categoria, Integer> implements ICategoriaService{
    private final CategoriaRepo repo;

    @Override
    protected CategoriaRepo getRepo() {
        return repo;
    }

    @Override
    public List<CategoriaResponseDTO> listar() {
        return repo.findAllByOrderByNombre().stream()
                .map(c -> new CategoriaResponseDTO(
                        c.getId(), c.getNombre(), c.getDescripcion(), c.getIconoUrl()))
                .toList();
    }
}
