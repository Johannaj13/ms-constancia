package itch.tpw.client;

import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Component
public class EventoClient {

    private final WebClient webClient;

    public EventoClient(WebClient.Builder builder) {
        this.webClient = builder.baseUrl("http://ms-eventos").build();
    }

    public EventoResponse obtenerEvento(Long id, String token) {
        try {
            System.out.println(">>> Consultando ms-eventos para evento ID: " + id);

            var request = webClient.get()
                    .uri("/api/v1/eventos/{id}", id);

            if (token != null && !token.isBlank()) {
                String headerAuth = token.startsWith("Bearer ") ? token : "Bearer " + token;
                request.header("Authorization", headerAuth);
            }

            EventoResponse response = request.retrieve()
                    .bodyToMono(EventoResponse.class)
                    .block();

            System.out.println(">>> Evento obtenido de ms-eventos: " + response);
            return response;
        } catch (Exception e) {
            System.err.println(">>> Error al consultar ms-eventos para ID " + id + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Respuesta de GET /api/v1/eventos/{id} (ms-eventos de Roberta).
     * estado: PROGRAMADO, EN_RIESGO, MANTENIDO, REPROGRAMADO, CAMBIO_UBICACION, CANCELADO, FINALIZADO
     */
    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EventoResponse {
        private Long id;
        private String titulo;
        private String descripcion;
        private Long categoria;
        private Long espacio;
        private Long organizador;
        private Integer cupoMaximo;
        private Boolean esAlAireLibre;
        private String estado;

        // Opcionales: ms-eventos no los guarda, pero sus consultas pueden traerlos de la Agenda.
        // Solo se usan para mostrarlos en el PDF; si no llegan, el PDF dice "en desarrollo".
        @JsonAlias({"fecha", "fechaInicial", "fecha_inicio"})
        private String fechaInicio;

        @JsonAlias({"fechaFinal", "fechaTermino", "fecha_fin"})
        private String fechaFin;
    }
}