package itch.tpw.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Le dice al front que constancia puede mostrar un estudiante en un evento.
 *
 * tipo:
 *  - EN_CURSO          -> el evento no ha finalizado: boton "Constancia en curso"
 *  - DEFINITIVA        -> el evento finalizo y ya hay constancia: descargar con folioUnico
 *  - PENDIENTE_EMISION -> el evento finalizo pero aun no hay constancia emitida
 *  - CANCELADO         -> el evento fue cancelado
 *  - NO_INSCRITO       -> el estudiante no aparece en el evento
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EstadoConstanciaDTO {
    private Long estudianteId;
    private Long eventoId;
    private String tituloEvento;
    private String estadoEvento; // tal cual lo manda ms-eventos (null si no respondio)
    private String tipo;
    private String folioUnico;
    private String mensaje;
}