package itch.tpw.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "constancias")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Constancia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "estudiante_id", nullable = false)
    private Long estudiante;

    @Column(name = "evento_id", nullable = false)
    private Long evento;

    @Column(name = "folio_unico", nullable = false, unique = true)
    private String folioUnico;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDateTime fechaEmision;

    @Column(name = "porcentaje_asistencia")
    private Double porcentajeAsistencia;

    /** Ruta de descarga: el PDF se genera al momento, ya no se guarda en disco. */
    @Column(name = "url_documento_pdf")
    private String urlDocumentoPDF;

    /** Nombre y evento tal como estaban al emitirla (para regenerar el PDF identico). */
    @Column(name = "nombre_estudiante")
    private String nombreEstudiante;

    @Column(name = "titulo_evento")
    private String tituloEvento;
}