package itch.tpw.client;

import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Component
public class UsuarioClient {

    private final WebClient webClient;

    public UsuarioClient(WebClient.Builder builder) {
        this.webClient = builder.baseUrl("http://ms-usuarios").build();
    }

    public UsuarioResponse obtenerUsuario(Long id, String token) {
        try {
            var request = webClient.get()
                    .uri("/api/v1/usuarios/{id}", id);

            if (token != null && !token.isBlank()) {
                String headerAuth = token.startsWith("Bearer ") ? token : "Bearer " + token;
                request.header("Authorization", headerAuth);
            }

            UsuarioResponse response = request.retrieve()
                    .bodyToMono(UsuarioResponse.class)
                    .block();

            System.out.println(">>> Estudiante obtenido de ms-usuarios: " + response);
            return response;
        } catch (Exception e) {
            System.err.println(">>> Error al consultar ms-usuarios para ID " + id + ": " + e.getMessage());
            return null;
        }
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class UsuarioResponse {
        private Long id;
        private String nombre;
        private String apellidos;
        private String email;
        private String estado;
        private String tipoUsuario;
    }
}