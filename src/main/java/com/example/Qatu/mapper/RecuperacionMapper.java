package com.example.Qatu.mapper;

import java.time.LocalDateTime;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.example.Qatu.dto.CuentaRecuperableDTO;
import com.example.Qatu.models.Administrador;
import com.example.Qatu.models.CodigoRecuperacion;
import com.example.Qatu.security.CustomUserDetails;

@Mapper(componentModel = "spring")
public interface RecuperacionMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "usadoEn", ignore = true)
    @Mapping(target = "intentos", constant = "0")
    @Mapping(target = "rol", source = "cuenta.rol")
    @Mapping(target = "cuentaId", source = "cuenta.id")
    @Mapping(target = "codigoHash", source = "codigoHash")
    @Mapping(target = "creadoEn", source = "creadoEn")
    @Mapping(target = "venceEn", source = "venceEn")
    @Mapping(target = "administrador", source = "administrador")
    CodigoRecuperacion toEntity(CustomUserDetails cuenta, String codigoHash,
            LocalDateTime creadoEn, LocalDateTime venceEn, Administrador administrador);

    @Mapping(target = "email", source = "username")
    CuentaRecuperableDTO toCuenta(CustomUserDetails cuenta);
}
