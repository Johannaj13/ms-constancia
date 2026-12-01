package itch.tpw.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConstanciaDisponibleDTO {
    private Long estudianteId;
    private String nombreCompleto;
    private String email;
    private Integer diasAsistidos;
    private Integer totalDiasEvento;
    private Double porcentajeAsistencia;
    private boolean yaGenerada;
    private String folioUnico;
}