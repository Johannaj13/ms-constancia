package itch.tpw.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import itch.tpw.config.UsuarioAutenticado;
import itch.tpw.dto.ConstanciaDisponibleDTO;
import itch.tpw.dto.ConstanciaRequestDTO;
import itch.tpw.dto.EstadoConstanciaDTO;
import itch.tpw.dto.PorcentajeEventoDTO;
import itch.tpw.entity.ConfiguracionEvento;
import itch.tpw.entity.Constancia;
import itch.tpw.service.ConstanciaService;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1/constancias")
public class ConstanciaController {

    private final ConstanciaService constanciaService;

    public ConstanciaController(ConstanciaService constanciaService) {
        this.constanciaService = constanciaService;
    }

    @PutMapping("/evento/{eventoId}/porcentaje")
    public ResponseEntity<?> configurarPorcentaje(
            @PathVariable Long eventoId,
            @RequestBody PorcentajeEventoDTO request) {
        try {
            ConfiguracionEvento config = constanciaService.configurarPorcentajeEvento(
                    eventoId, request.getPorcentajeMinimo());
            return ResponseEntity.ok(config);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @PostMapping
    public ResponseEntity<?> crearConstancia(
            @RequestHeader(value = "Authorization", required = false) String token,
            @RequestBody ConstanciaRequestDTO request) {
        try {
            Constancia nuevaConstancia = constanciaService.generarConstancia(request, token);
            return ResponseEntity.status(HttpStatus.CREATED).body(nuevaConstancia);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @PostMapping("/evento/{eventoId}/lote")
    public ResponseEntity<List<Constancia>> generarEnLote(
            @PathVariable Long eventoId,
            @RequestHeader(value = "Authorization", required = false) String token) {
        List<Constancia> generadas = constanciaService.generarConstanciasEnLote(eventoId, token);
        return ResponseEntity.status(HttpStatus.CREATED).body(generadas);
    }

    @GetMapping("/estudiante/{estudianteId}")
    public ResponseEntity<?> listarPorEstudiante(
            @PathVariable Long estudianteId,
            @AuthenticationPrincipal UsuarioAutenticado yo,
            HttpServletRequest req) {
        /* TEMPORAL: desactivado para pruebas sin token
        if (yo == null) {
            return error(HttpStatus.UNAUTHORIZED, "NO_AUTENTICADO", "Falta el token de autenticacion", req);
        }

        if (!yo.esDuenoOAdmin(estudianteId) && !"ORGANIZADOR".equals(yo.rol())) {
            return error(HttpStatus.FORBIDDEN, "SIN_PERMISO", "Solo puedes ver tus propias constancias", req);
        }
        */
        return ResponseEntity.ok(constanciaService.obtenerPorEstudiante(estudianteId));
    }

    // ===================== CONSTANCIA EN CURSO =====================

    /** Para el front: dice si mostrar "Constancia en curso" o "Descargar constancia". */
    @GetMapping("/estudiante/{estudianteId}/evento/{eventoId}/estado")
    public ResponseEntity<?> estadoConstancia(
            @PathVariable Long estudianteId,
            @PathVariable Long eventoId,
            @RequestHeader(value = "Authorization", required = false) String token,
            @AuthenticationPrincipal UsuarioAutenticado yo,
            HttpServletRequest req) {
        try {
            EstadoConstanciaDTO estado = constanciaService.consultarEstadoConstancia(estudianteId, eventoId, token, yo);
            return ResponseEntity.ok(estado);
        } catch (AccessDeniedException e) {
            return error(HttpStatus.FORBIDDEN, codigoPermiso(yo), e.getMessage(), req);
        }
    }

    /** Descarga el PDF provisional mientras el evento no esta FINALIZADO. */
    @GetMapping("/estudiante/{estudianteId}/evento/{eventoId}/en-curso/pdf")
    public ResponseEntity<?> descargarConstanciaEnCurso(
            @PathVariable Long estudianteId,
            @PathVariable Long eventoId,
            @RequestHeader(value = "Authorization", required = false) String token,
            @AuthenticationPrincipal UsuarioAutenticado yo,
            HttpServletRequest req) {
        try {
            byte[] pdf = constanciaService.generarConstanciaEnCurso(estudianteId, eventoId, token, yo);
            String nombreArchivo = "constancia-en-curso-evento-" + eventoId + ".pdf";
            return ResponseEntity.ok()
                    .header("Content-Disposition", "attachment; filename=\"" + nombreArchivo + "\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdf);
        } catch (AccessDeniedException e) {
            return error(HttpStatus.FORBIDDEN, codigoPermiso(yo), e.getMessage(), req);
        } catch (NoSuchElementException e) {
            return error(HttpStatus.NOT_FOUND, "NO_INSCRITO", e.getMessage(), req);
        } catch (IllegalStateException e) {
            return error(HttpStatus.CONFLICT, "EVENTO_NO_EN_CURSO", e.getMessage(), req);
        }
    }

    // ===================== Consultas =====================

    @GetMapping("/evento/{eventoId}")
    public ResponseEntity<List<Constancia>> listarPorEvento(@PathVariable Long eventoId) {
        return ResponseEntity.ok(constanciaService.obtenerPorEvento(eventoId));
    }

    @GetMapping("/evento/{eventoId}/disponibles")
    public ResponseEntity<List<ConstanciaDisponibleDTO>> listarDisponiblesPorEvento(
            @PathVariable Long eventoId,
            @RequestHeader(value = "Authorization", required = false) String token) {
        return ResponseEntity.ok(constanciaService.obtenerDisponiblesPorEvento(eventoId, token));
    }

    @GetMapping("/fechas")
    public ResponseEntity<List<Constancia>> listarPorFechas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return ResponseEntity.ok(constanciaService.obtenerPorFechas(desde, hasta));
    }

    @GetMapping("/folio/{folioUnico}")
    public ResponseEntity<Constancia> obtenerPorFolio(@PathVariable String folioUnico) {
        return ResponseEntity.ok(constanciaService.obtenerPorFolio(folioUnico));
    }

    @GetMapping("/folio/{folioUnico}/pdf")
    public ResponseEntity<?> descargarPdf(
            @PathVariable String folioUnico,
            @RequestHeader(value = "Authorization", required = false) String token,
            @AuthenticationPrincipal UsuarioAutenticado yo,
            HttpServletRequest req) throws Exception {
        try {
            /* TEMPORAL: desactivado para pruebas sin token
            if (yo == null) {
                return error(HttpStatus.UNAUTHORIZED, "NO_AUTENTICADO", "Falta el token de autenticacion", req);
            }
            */

            Constancia constancia = constanciaService.obtenerConstanciaParaDescarga(folioUnico, yo, token);
            byte[] contenido = constanciaService.generarPdfDefinitiva(constancia, token);

            return ResponseEntity.ok()
                    .header("Content-Disposition", "attachment; filename=\"" + constancia.getFolioUnico() + ".pdf\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(contenido);
        } catch (AccessDeniedException e) {
            return error(HttpStatus.FORBIDDEN, codigoPermiso(yo), e.getMessage(), req);
        }
    }

    /** DOS_PASOS_REQUERIDO si al usuario le falta la verificacion en dos pasos; si no, SIN_PERMISO. */
    private String codigoPermiso(UsuarioAutenticado yo) {
        return yo != null && yo.faltaDosPasos() ? "DOS_PASOS_REQUERIDO" : "SIN_PERMISO";
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String error, String mensaje, HttpServletRequest req) {
        return ResponseEntity.status(status).body(Map.of(
                "timestamp", LocalDateTime.now(ZoneId.of("America/Mexico_City")).withNano(0).toString(),
                "status", status.value(),
                "error", error,
                "message", mensaje != null ? mensaje : "",
                "path", req.getRequestURI(),
                "detalles", List.of()
        ));
    }
}