package com.example.Qatu.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.example.Qatu.models.Administrador;

@Mapper(componentModel = "spring")
public interface AdministradorMapper {

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "nombre", source = "nombre")
    @Mapping(target = "email", source = "email")
    @Mapping(target = "password", source = "passwordCifrada")
    Administrador toEntity(String nombre, String email, String passwordCifrada);
}
