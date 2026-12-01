package itch.tpw.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "configuracion_evento")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfiguracionEvento {

    @Id
    @Column(name = "evento_id", nullable = false)
    private Long eventoId;

    @Column(name = "porcentaje_minimo", nullable = false)
    private Double porcentajeMinimo;
}