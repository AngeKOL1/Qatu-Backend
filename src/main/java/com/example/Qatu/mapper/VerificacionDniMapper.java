package com.example.Qatu.mapper;

import java.time.LocalDateTime;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.example.Qatu.dto.VerificacionDniDTO;
import com.example.Qatu.models.VerificacionDni;
import com.example.Qatu.models.enums.EstadoVerificacionDni;
import com.example.Qatu.models.enums.RolCuenta;

@Mapper(componentModel = "spring")
public interface VerificacionDniMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "estado", constant = "PENDIENTE")
    @Mapping(target = "resueltoEn", ignore = true)
    @Mapping(target = "firma", ignore = true)
    VerificacionDni toEntity(RolCuenta rol, Integer cuentaId, String transaccionId, String nonce,
            String datosPedidos, LocalDateTime creadoEn, LocalDateTime venceEn);

    @Mapping(target = "id", source = "verificacion.id")
    @Mapping(target = "venceEn", source = "verificacion.venceEn")
    @Mapping(target = "estado", source = "estado")
    @Mapping(target = "mensaje", source = "estado.mensaje")
    @Mapping(target = "enlace", source = "enlace")
    VerificacionDniDTO toDTO(VerificacionDni verificacion, EstadoVerificacionDni estado, String enlace);
}
