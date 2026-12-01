package itch.tpw.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AsistenciaDTO {
    private Long estudianteId;
    private Long eventoId;
    private Integer diasAsistidos;
    private Integer totalDiasEvento;
    private Integer estatus;
}