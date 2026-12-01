package itch.tpw.service;

import itch.tpw.client.EventoClient;
import itch.tpw.client.UsuarioClient;
import itch.tpw.config.DosPasosObligatorio;
import itch.tpw.config.UsuarioAutenticado;
import itch.tpw.dto.AsistenciaDTO;
import itch.tpw.dto.ConstanciaDisponibleDTO;
import itch.tpw.dto.ConstanciaRequestDTO;
import itch.tpw.dto.EstadoConstanciaDTO;
import itch.tpw.entity.ConfiguracionEvento;
import itch.tpw.entity.Constancia;
import itch.tpw.repository.ConfiguracionEventoRepository;
import itch.tpw.repository.ConstanciaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ConstanciaService {

    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");

    /** Como interpreta ms-constancias el estado que manda ms-eventos. */
    private enum EstadoEvento { EN_CURSO, FINALIZADO, CANCELADO, DESCONOCIDO }

    private final ConstanciaRepository constanciaRepository;
    private final ConfiguracionEventoRepository configuracionEventoRepository;
    private final WebClient.Builder webClientBuilder;
    private final PdfService pdfService;
    private final UsuarioClient usuarioClient;
    private final EventoClient eventoClient;

    public ConstanciaService(
            ConstanciaRepository constanciaRepository,
            ConfiguracionEventoRepository configuracionEventoRepository,
            WebClient.Builder webClientBuilder,
            PdfService pdfService,
            UsuarioClient usuarioClient,
            EventoClient eventoClient) {
        this.constanciaRepository = constanciaRepository;
        this.configuracionEventoRepository = configuracionEventoRepository;
        this.webClientBuilder = webClientBuilder;
        this.pdfService = pdfService;
        this.usuarioClient = usuarioClient;
        this.eventoClient = eventoClient;
    }

    public ConfiguracionEvento configurarPorcentajeEvento(Long eventoId, Double porcentajeMinimo) {
        if (porcentajeMinimo == null || porcentajeMinimo <= 0 || porcentajeMinimo > 100) {
            throw new IllegalArgumentException("El porcentaje minimo debe estar entre 1 y 100.");
        }
        ConfiguracionEvento config = ConfiguracionEvento.builder()
                .eventoId(eventoId)
                .porcentajeMinimo(porcentajeMinimo)
                .build();
        return configuracionEventoRepository.save(config);
    }

    public Double obtenerPorcentajeMinimoEvento(Long eventoId) {
        return configuracionEventoRepository.findById(eventoId)
                .map(ConfiguracionEvento::getPorcentajeMinimo)
                .orElse(100.0);
    }

    // ===================== CONSTANCIA DEFINITIVA =====================

    public Constancia generarConstancia(ConstanciaRequestDTO request, String token) {
        if (constanciaRepository.existsByEstudianteAndEvento(request.getEstudianteId(), request.getEventoId())) {
            throw new RuntimeException("Ya existe una constancia generada para este estudiante en este evento.");
        }

        List<AsistenciaDTO> asistenciasEvento = obtenerAsistenciasPorEvento(request.getEventoId(), token);
        AsistenciaDTO asistencia = asistenciasEvento.stream()
                .filter(a -> request.getEstudianteId().equals(a.getEstudianteId()))
                .findFirst()
                .orElse(null);

        if (asistencia == null || asistencia.getTotalDiasEvento() == null || asistencia.getTotalDiasEvento() == 0) {
            throw new IllegalArgumentException("El total de días del evento no puede ser cero o no se encontró registro de asistencia.");
        }

        double porcentajeMinimo = obtenerPorcentajeMinimoEvento(request.getEventoId());
        double porcentajeAsistencia = Math.min(
                ((double) asistencia.getDiasAsistidos() / asistencia.getTotalDiasEvento()) * 100.0,
                100.0
        );

        if (porcentajeAsistencia < porcentajeMinimo) {
            throw new RuntimeException("No se puede emitir la constancia. El estudiante tiene "
                    + String.format("%.2f", porcentajeAsistencia) + "% y el evento requiere "
                    + String.format("%.2f", porcentajeMinimo) + "%.");
        }

        String nombreEstudiante = nombreDe(request.getEstudianteId(), token);
        EventoClient.EventoResponse evento = eventoClient.obtenerEvento(request.getEventoId(), token);
        String tituloEvento = tituloDe(evento, request.getEventoId());

        String folio = nuevoFolio();
        Constancia constancia = Constancia.builder()
                .estudiante(request.getEstudianteId())
                .evento(request.getEventoId())
                .folioUnico(folio)
                .fechaEmision(LocalDateTime.now(ZONA))
                .porcentajeAsistencia(porcentajeAsistencia)
                .nombreEstudiante(nombreEstudiante)
                .tituloEvento(tituloEvento)
                .urlDocumentoPDF(rutaDescarga(folio))
                .build();

        return constanciaRepository.save(constancia);
    }

    public List<Constancia> generarConstanciasEnLote(Long eventoId, String token) {
        List<ConstanciaDisponibleDTO> disponibles = obtenerDisponiblesPorEvento(eventoId, token);

        EventoClient.EventoResponse evento = eventoClient.obtenerEvento(eventoId, token);
        String tituloEvento = tituloDe(evento, eventoId);

        List<Constancia> generadas = new ArrayList<>();

        for (ConstanciaDisponibleDTO alumno : disponibles) {
            if (alumno.isYaGenerada()) {
                continue;
            }

            String folio = nuevoFolio();
            Constancia constancia = Constancia.builder()
                    .estudiante(alumno.getEstudianteId())
                    .evento(eventoId)
                    .folioUnico(folio)
                    .fechaEmision(LocalDateTime.now(ZONA))
                    .porcentajeAsistencia(alumno.getPorcentajeAsistencia())
                    .nombreEstudiante(alumno.getNombreCompleto())
                    .tituloEvento(tituloEvento)
                    .urlDocumentoPDF(rutaDescarga(folio))
                    .build();

            generadas.add(constanciaRepository.save(constancia));
        }

        return generadas;
    }

    public List<ConstanciaDisponibleDTO> obtenerDisponiblesPorEvento(Long eventoId, String token) {
        List<AsistenciaDTO> asistencias = obtenerAsistenciasPorEvento(eventoId, token);
        double porcentajeMinimo = obtenerPorcentajeMinimoEvento(eventoId);

        Map<Long, String> constanciasEmitidas = constanciaRepository.findByEvento(eventoId).stream()
                .collect(Collectors.toMap(
                        Constancia::getEstudiante,
                        Constancia::getFolioUnico,
                        (existente, nuevo) -> existente
                ));

        List<ConstanciaDisponibleDTO> disponibles = new ArrayList<>();

        for (AsistenciaDTO asistencia : asistencias) {
            if (asistencia.getTotalDiasEvento() == null || asistencia.getTotalDiasEvento() <= 0
                    || asistencia.getDiasAsistidos() == null) {
                continue;
            }

            double porcentaje = Math.min(
                    ((double) asistencia.getDiasAsistidos() / asistencia.getTotalDiasEvento()) * 100.0,
                    100.0
            );

            if (porcentaje < porcentajeMinimo) {
                continue;
            }

            Long estudianteId = asistencia.getEstudianteId();
            String nombreCompleto = "Estudiante ID: " + estudianteId;
            String email = null;

            UsuarioClient.UsuarioResponse usuario = usuarioClient.obtenerUsuario(estudianteId, token);
            if (usuario != null) {
                if (usuario.getNombre() != null && !usuario.getNombre().isBlank()) {
                    String apellidos = usuario.getApellidos() != null ? " " + usuario.getApellidos() : "";
                    nombreCompleto = (usuario.getNombre() + apellidos).trim();
                }
                email = usuario.getEmail();
            }

            String folioExistente = constanciasEmitidas.get(estudianteId);

            disponibles.add(ConstanciaDisponibleDTO.builder()
                    .estudianteId(estudianteId)
                    .nombreCompleto(nombreCompleto)
                    .email(email)
                    .diasAsistidos(asistencia.getDiasAsistidos())
                    .totalDiasEvento(asistencia.getTotalDiasEvento())
                    .porcentajeAsistencia(porcentaje)
                    .yaGenerada(folioExistente != null)
                    .folioUnico(folioExistente)
                    .build());
        }

        return disponibles;
    }

    /**
     * Un estudiante solo descarga la definitiva cuando el evento ya esta FINALIZADO.
     * Admin y organizador (con dos pasos activos) pueden descargar siempre.
     */
    public Constancia obtenerConstanciaParaDescarga(String folioUnico, UsuarioAutenticado yo, String token) {
        if (yo == null) {
            throw new AccessDeniedException("No se pudo verificar la sesion del usuario.");
        }

        Constancia constancia = obtenerPorFolio(folioUnico);

        if (!esAdminUOrganizador(yo)) {
            if (!yo.esDuenoOAdmin(constancia.getEstudiante())) {
                throw new AccessDeniedException("Solo puedes descargar tus propias constancias.");
            }
            double porcentajeRequerido = obtenerPorcentajeMinimoEvento(constancia.getEvento());
            double porcentajeObtenido = constancia.getPorcentajeAsistencia() != null
                    ? constancia.getPorcentajeAsistencia()
                    : 100.0;

            if (porcentajeObtenido < porcentajeRequerido) {
                throw new AccessDeniedException("No cumples con el porcentaje de asistencia requerido ("
                        + String.format("%.0f%%", porcentajeRequerido) + ") para descargar esta constancia.");
            }

            // Solo se bloquea si ms-eventos confirma que sigue en curso
            EventoClient.EventoResponse evento = eventoClient.obtenerEvento(constancia.getEvento(), token);
            if (estadoDe(evento) == EstadoEvento.EN_CURSO) {
                throw new AccessDeniedException("El evento aun no finaliza. Mientras tanto puedes descargar "
                        + "tu constancia de participacion en curso.");
            }
        }
        return constancia;
    }

    // ===================== CONSTANCIA EN CURSO =====================

    /**
     * Le dice al front que constancia mostrar para un estudiante en un evento.
     */
    public EstadoConstanciaDTO consultarEstadoConstancia(Long estudianteId, Long eventoId, String token, UsuarioAutenticado yo) {
        verificarAccesoEstudiante(estudianteId, yo);

        EventoClient.EventoResponse evento = eventoClient.obtenerEvento(eventoId, token);
        EstadoEvento estado = estadoDe(evento);
        Constancia definitiva = buscarConstancia(estudianteId, eventoId);
        boolean inscrito = buscarAsistencia(estudianteId, eventoId, token) != null;

        String tipo;
        String mensaje;
        if (definitiva != null && estado != EstadoEvento.EN_CURSO) {
            tipo = "DEFINITIVA";
            mensaje = "Tu constancia ya esta disponible para descargar.";
        } else if (estado == EstadoEvento.CANCELADO) {
            tipo = "CANCELADO";
            mensaje = "El evento fue cancelado, no hay constancia disponible.";
        } else if (!inscrito && definitiva == null) {
            tipo = "NO_INSCRITO";
            mensaje = "No apareces registrado en este evento.";
        } else if (estado == EstadoEvento.FINALIZADO) {
            tipo = "PENDIENTE_EMISION";
            mensaje = "El evento finalizo, pero aun no hay constancia emitida "
                    + "(puede estar pendiente o no se alcanzo el porcentaje minimo).";
        } else {
            tipo = "EN_CURSO";
            mensaje = "El evento sigue en curso. Puedes descargar tu constancia de participacion en curso.";
        }

        return EstadoConstanciaDTO.builder()
                .estudianteId(estudianteId)
                .eventoId(eventoId)
                .tituloEvento(tituloDe(evento, eventoId))
                .estadoEvento(evento != null ? evento.getEstado() : null)
                .tipo(tipo)
                .folioUnico("DEFINITIVA".equals(tipo) ? definitiva.getFolioUnico() : null)
                .mensaje(mensaje)
                .build();
    }

    /**
     * Genera al vuelo el PDF provisional. No se guarda en BD ni en disco.
     *
     * @throws IllegalStateException  si el evento esta FINALIZADO o CANCELADO (-> 409)
     * @throws NoSuchElementException si el estudiante no esta en el evento (-> 404)
     */
    public byte[] generarConstanciaEnCurso(Long estudianteId, Long eventoId, String token, UsuarioAutenticado yo) {
        verificarAccesoEstudiante(estudianteId, yo);

        EventoClient.EventoResponse evento = eventoClient.obtenerEvento(eventoId, token);
        EstadoEvento estado = estadoDe(evento);
        if (estado == EstadoEvento.FINALIZADO) {
            throw new IllegalStateException("El evento ya finalizo. Descarga tu constancia definitiva.");
        }
        if (estado == EstadoEvento.CANCELADO) {
            throw new IllegalStateException("El evento fue cancelado, no se puede emitir constancia.");
        }

        AsistenciaDTO asistencia = buscarAsistencia(estudianteId, eventoId, token);
        if (asistencia == null && buscarConstancia(estudianteId, eventoId) == null) {
            throw new NoSuchElementException("No apareces registrado en este evento.");
        }

        byte[] pdf = pdfService.generarConstanciaEnCursoPdf(
                nombreDe(estudianteId, token),
                tituloDe(evento, eventoId),
                evento != null ? parsearFecha(evento.getFechaInicio(), false) : null,
                evento != null ? parsearFecha(evento.getFechaFin(), true) : null,
                asistencia != null ? asistencia.getDiasAsistidos() : null,
                asistencia != null ? asistencia.getTotalDiasEvento() : null,
                "PROV-" + eventoId + "-" + estudianteId
        );
        if (pdf == null) {
            throw new RuntimeException("No se pudo generar el PDF de la constancia en curso.");
        }
        return pdf;
    }

    // ===================== Consultas =====================

    public List<Constancia> obtenerPorFechas(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null) {
            return constanciaRepository.findByFechaEmisionBetween(
                    desde.atStartOfDay(),
                    hasta.atTime(LocalTime.MAX)
            );
        } else if (desde != null) {
            return constanciaRepository.findByFechaEmisionAfter(desde.atStartOfDay());
        } else if (hasta != null) {
            return constanciaRepository.findByFechaEmisionBefore(hasta.atTime(LocalTime.MAX));
        }
        return constanciaRepository.findAll();
    }

    public List<Constancia> obtenerPorEstudiante(Long estudianteId) {
        return constanciaRepository.findByEstudiante(estudianteId);
    }

    public List<Constancia> obtenerPorEvento(Long eventoId) {
        return constanciaRepository.findByEvento(eventoId);
    }

    public Constancia obtenerPorFolio(String folioUnico) {
        return constanciaRepository.findByFolioUnico(folioUnico)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Constancia no encontrada con el folio: " + folioUnico));
    }

    /**
     * Genera al momento el PDF de una constancia definitiva ya emitida.
     * Usa el nombre y evento guardados al emitirla; las constancias viejas (sin esos datos)
     * los consultan a ms-usuarios / ms-eventos.
     */
    public byte[] generarPdfDefinitiva(Constancia constancia, String token) {
        String nombre = constancia.getNombreEstudiante() != null
                ? constancia.getNombreEstudiante()
                : nombreDe(constancia.getEstudiante(), token);
        String titulo = constancia.getTituloEvento() != null
                ? constancia.getTituloEvento()
                : tituloDe(eventoClient.obtenerEvento(constancia.getEvento(), token), constancia.getEvento());

        byte[] pdf = pdfService.generarConstanciaPdf(
                constancia.getFolioUnico(), nombre, titulo,
                constancia.getPorcentajeAsistencia(), constancia.getFechaEmision());
        if (pdf == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo generar el PDF de la constancia " + constancia.getFolioUnico());
        }
        return pdf;
    }

    // ===================== Ayudantes =====================

    private static String nuevoFolio() {
        return "CONST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private static String rutaDescarga(String folio) {
        return "/api/v1/constancias/folio/" + folio + "/pdf";
    }

    private List<AsistenciaDTO> obtenerAsistenciasPorEvento(Long eventoId, String token) {
        try {
            var reqAsistencia = webClientBuilder.build()
                    .get()
                    //ms-asistencia
                    .uri("http://ms-asistencia/api/v1/asistencias/evento/{eventoId}", eventoId);

            if (token != null && !token.isBlank()) {
                String headerAuth = token.startsWith("Bearer ") ? token : "Bearer " + token;
                reqAsistencia.header("Authorization", headerAuth);
            }

            List<AsistenciaDTO> lista = reqAsistencia.retrieve()
                    .bodyToFlux(AsistenciaDTO.class)
                    .collectList()
                    .block();

            return lista != null ? lista : Collections.emptyList();
        } catch (Exception e) {
            System.err.println(">>> No se pudo conectar a ms-asistencias para evento " + eventoId + ": " + e.getMessage());
            return Collections.emptyList();
        }
    }

    private AsistenciaDTO buscarAsistencia(Long estudianteId, Long eventoId, String token) {
        return obtenerAsistenciasPorEvento(eventoId, token).stream()
                .filter(a -> estudianteId.equals(a.getEstudianteId()))
                .findFirst()
                .orElse(null);
    }

    private Constancia buscarConstancia(Long estudianteId, Long eventoId) {
        return constanciaRepository.findByEstudiante(estudianteId).stream()
                .filter(c -> eventoId.equals(c.getEvento()))
                .findFirst()
                .orElse(null);
    }

    /**
     * true si es ADMINISTRADOR u ORGANIZADOR con dos pasos activos.
     * Si es staff pero le falta la verificacion en dos pasos, se le niega el acceso.
     */
    private boolean esAdminUOrganizador(UsuarioAutenticado yo) {
        boolean esStaff = yo.esAdministrador() || "ORGANIZADOR".equals(yo.rol());
        if (esStaff && yo.faltaDosPasos()) {
            throw new AccessDeniedException(DosPasosObligatorio.MENSAJE);
        }
        return esStaff;
    }

    private void verificarAccesoEstudiante(Long estudianteId, UsuarioAutenticado yo) {
        if (yo == null) {
            throw new AccessDeniedException("No se pudo verificar la sesion del usuario.");
        }
        if (!esAdminUOrganizador(yo) && !yo.esDuenoOAdmin(estudianteId)) {
            throw new AccessDeniedException("Solo puedes consultar tus propias constancias.");
        }
    }

    private String nombreDe(Long estudianteId, String token) {
        UsuarioClient.UsuarioResponse usuario = usuarioClient.obtenerUsuario(estudianteId, token);
        if (usuario != null && usuario.getNombre() != null && !usuario.getNombre().isBlank()) {
            String apellidos = usuario.getApellidos() != null ? " " + usuario.getApellidos() : "";
            return (usuario.getNombre() + apellidos).trim();
        }
        return "Estudiante ID: " + estudianteId;
    }

    private String tituloDe(EventoClient.EventoResponse evento, Long eventoId) {
        if (evento != null && evento.getTitulo() != null && !evento.getTitulo().isBlank()) {
            return evento.getTitulo().trim();
        }
        return "Evento ID: " + eventoId;
    }

    /**
     * FINALIZADO -> terminado; CANCELADO -> cancelado;
     * PROGRAMADO, EN_RIESGO, MANTENIDO, REPROGRAMADO, CAMBIO_UBICACION -> en curso;
     * sin respuesta de ms-eventos -> desconocido.
     */
    private EstadoEvento estadoDe(EventoClient.EventoResponse evento) {
        if (evento == null || evento.getEstado() == null || evento.getEstado().isBlank()) {
            return EstadoEvento.DESCONOCIDO;
        }
        return switch (evento.getEstado().trim().toUpperCase()) {
            case "FINALIZADO" -> EstadoEvento.FINALIZADO;
            case "CANCELADO" -> EstadoEvento.CANCELADO;
            default -> EstadoEvento.EN_CURSO;
        };
    }

    /**
     * Solo para mostrar fechas en el PDF (si ms-eventos las trae de la Agenda).
     * Acepta "2026-11-30", "2026-11-30T18:00:00" o "2026-11-30T18:00:00-06:00".
     */
    private static LocalDateTime parsearFecha(String valor, boolean finDelDia) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String v = valor.trim();
        try {
            return LocalDateTime.parse(v);
        } catch (DateTimeParseException ignorada) {
            // probar el siguiente formato
        }
        try {
            return OffsetDateTime.parse(v).atZoneSameInstant(ZONA).toLocalDateTime();
        } catch (DateTimeParseException ignorada) {
            // probar el siguiente formato
        }
        try {
            LocalDate d = LocalDate.parse(v);
            return finDelDia ? d.atTime(LocalTime.MAX) : d.atStartOfDay();
        } catch (DateTimeParseException ignorada) {
            return null;
        }
    }
}