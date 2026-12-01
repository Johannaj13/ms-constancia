package itch.tpw.service;

import com.lowagie.text.*;
import com.lowagie.text.Image;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
public class PdfService {

    private static final Locale ES_MX = Locale.forLanguageTag("es-MX");
    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private static final DateTimeFormatter FECHA_LARGA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ES_MX);

    // ===================== CONSTANCIA DEFINITIVA =====================

    /**
     * Genera en memoria la constancia definitiva (no se guarda en disco).
     * Usa la fecha de emision guardada para que el PDF salga igual cada vez que se descarga.
     * Devuelve null si falla.
     */
    public byte[] generarConstanciaPdf(String folio, String nombreEstudiante, String tituloEvento,
                                       Double porcentajeAsistencia, LocalDateTime fechaEmision) {
        LocalDateTime fechaDocumento = fechaEmision != null ? fechaEmision : LocalDateTime.now(ZONA);
        String textoPorcentaje = (porcentajeAsistencia != null)
                ? String.format("%.0f%%", porcentajeAsistencia)
                : "100%";

        try (ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 50, 50, 50, 50);
            PdfWriter.getInstance(document, salida);
            document.open();

            agregarMarco(document, new Color(44, 62, 80));
            agregarLogos(document);

            Font fontTitulo = new Font(Font.TIMES_ROMAN, 30, Font.BOLD, new Color(44, 62, 80));
            Paragraph titulo = new Paragraph("CONSTANCIA DE PARTICIPACIÓN", fontTitulo);
            titulo.setAlignment(Element.ALIGN_CENTER);
            titulo.setSpacingAfter(30);
            document.add(titulo);

            Font fontSubtitulo = new Font(Font.TIMES_ROMAN, 16, Font.ITALIC);
            Paragraph subtitulo = new Paragraph("Se otorga la presente a:", fontSubtitulo);
            subtitulo.setAlignment(Element.ALIGN_CENTER);
            subtitulo.setSpacingAfter(15);
            document.add(subtitulo);

            Font fontNombre = new Font(Font.HELVETICA, 24, Font.BOLD, new Color(20, 40, 80));
            Paragraph nombre = new Paragraph(nombreEstudiante.toUpperCase(), fontNombre);
            nombre.setAlignment(Element.ALIGN_CENTER);
            nombre.setSpacingAfter(25);
            document.add(nombre);

            Font fontTexto = new Font(Font.TIMES_ROMAN, 15, Font.NORMAL);
            Font fontEvento = new Font(Font.TIMES_ROMAN, 16, Font.BOLD | Font.ITALIC, new Color(44, 62, 80));

            Paragraph cuerpo = new Paragraph();
            cuerpo.setAlignment(Element.ALIGN_CENTER);
            cuerpo.add(new Chunk("Por su destacada participación y cumplimiento del " + textoPorcentaje + " de asistencia en el evento:\n\n", fontTexto));
            cuerpo.add(new Chunk("“" + tituloEvento + "”\n\n", fontEvento));
            cuerpo.add(new Chunk("Acreditando formalmente su dedicación académica y compromiso institucional.\n\n", fontTexto));
            cuerpo.setSpacingAfter(30);
            document.add(cuerpo);

            Font fontFolio = new Font(Font.COURIER, 12, Font.BOLD);
            Paragraph folioP = new Paragraph("Folio de Validación: " + folio, fontFolio);
            folioP.setAlignment(Element.ALIGN_CENTER);
            folioP.setSpacingAfter(10);
            document.add(folioP);

            Font fontFecha = new Font(Font.TIMES_ROMAN, 13, Font.NORMAL);
            Paragraph fecha = new Paragraph("Chilpancingo, Gro., a " + fechaDocumento.format(FECHA_LARGA), fontFecha);
            fecha.setAlignment(Element.ALIGN_CENTER);
            fecha.setSpacingAfter(60);
            document.add(fecha);

            agregarFirma(document);

            document.close();
            return salida.toByteArray();

        } catch (Exception e) {
            System.err.println("Error al generar PDF: " + e.getMessage());
            return null;
        }
    }

    // ===================== CONSTANCIA EN CURSO (provisional) =====================

    /**
     * Genera en memoria (no se guarda en disco ni en BD) la constancia provisional
     * para un evento que todavia no finaliza. Devuelve null si falla.
     */
    public byte[] generarConstanciaEnCursoPdf(
            String nombreEstudiante,
            String tituloEvento,
            LocalDateTime inicio,
            LocalDateTime fin,
            Integer diasAsistidos,
            Integer totalDias,
            String referencia) {

        Color azul = new Color(44, 62, 80);
        Color ambar = new Color(183, 121, 31);

        try (ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 50, 50, 50, 50);
            PdfWriter.getInstance(document, salida);
            document.open();

            agregarMarco(document, ambar);
            agregarLogos(document);

            Font fontAviso = new Font(Font.HELVETICA, 11, Font.BOLD, ambar);
            Paragraph aviso = new Paragraph("DOCUMENTO PROVISIONAL · EVENTO EN CURSO", fontAviso);
            aviso.setAlignment(Element.ALIGN_CENTER);
            aviso.setSpacingAfter(10);
            document.add(aviso);

            Font fontTitulo = new Font(Font.TIMES_ROMAN, 26, Font.BOLD, azul);
            Paragraph titulo = new Paragraph("CONSTANCIA DE PARTICIPACIÓN EN CURSO", fontTitulo);
            titulo.setAlignment(Element.ALIGN_CENTER);
            titulo.setSpacingAfter(25);
            document.add(titulo);

            Font fontSubtitulo = new Font(Font.TIMES_ROMAN, 16, Font.ITALIC);
            Paragraph subtitulo = new Paragraph("Se hace constar que:", fontSubtitulo);
            subtitulo.setAlignment(Element.ALIGN_CENTER);
            subtitulo.setSpacingAfter(15);
            document.add(subtitulo);

            Font fontNombre = new Font(Font.HELVETICA, 24, Font.BOLD, new Color(20, 40, 80));
            Paragraph nombre = new Paragraph(nombreEstudiante.toUpperCase(), fontNombre);
            nombre.setAlignment(Element.ALIGN_CENTER);
            nombre.setSpacingAfter(20);
            document.add(nombre);

            Font fontTexto = new Font(Font.TIMES_ROMAN, 15, Font.NORMAL);
            Font fontEvento = new Font(Font.TIMES_ROMAN, 16, Font.BOLD | Font.ITALIC, azul);

            Paragraph cuerpo = new Paragraph();
            cuerpo.setAlignment(Element.ALIGN_CENTER);
            cuerpo.add(new Chunk("se encuentra registrado(a) como participante en el evento:\n\n", fontTexto));
            cuerpo.add(new Chunk("“" + tituloEvento + "”\n\n", fontEvento));
            cuerpo.add(new Chunk(textoPeriodo(inicio, fin) + "\n\n", fontTexto));
            if (diasAsistidos != null && totalDias != null && totalDias > 0) {
                cuerpo.add(new Chunk("Asistencia registrada a la fecha: " + diasAsistidos + " de " + totalDias + " días.\n\n", fontTexto));
            }
            cuerpo.setSpacingAfter(15);
            document.add(cuerpo);

            Font fontNota = new Font(Font.TIMES_ROMAN, 11, Font.ITALIC, Color.DARK_GRAY);
            Paragraph nota = new Paragraph(
                    "Este documento acredita únicamente la inscripción y participación en curso. "
                    + "No sustituye a la Constancia de Participación, que estará disponible para su descarga "
                    + "al finalizar el evento, sujeta al porcentaje mínimo de asistencia.", fontNota);
            nota.setAlignment(Element.ALIGN_CENTER);
            nota.setSpacingAfter(20);
            document.add(nota);

            Font fontRef = new Font(Font.COURIER, 11, Font.BOLD);
            Paragraph ref = new Paragraph("Referencia: " + referencia, fontRef);
            ref.setAlignment(Element.ALIGN_CENTER);
            ref.setSpacingAfter(10);
            document.add(ref);

            Font fontFecha = new Font(Font.TIMES_ROMAN, 13, Font.NORMAL);
            Paragraph fecha = new Paragraph("Chilpancingo, Gro., a " + LocalDateTime.now(ZONA).format(FECHA_LARGA), fontFecha);
            fecha.setAlignment(Element.ALIGN_CENTER);
            fecha.setSpacingAfter(50);
            document.add(fecha);

            agregarFirma(document);

            document.close();
            return salida.toByteArray();

        } catch (Exception e) {
            System.err.println("Error al generar PDF en curso: " + e.getMessage());
            return null;
        }
    }

    // ===================== Piezas compartidas =====================

    private String textoPeriodo(LocalDateTime inicio, LocalDateTime fin) {
        if (inicio != null && fin != null && !inicio.toLocalDate().equals(fin.toLocalDate())) {
            return "que se lleva a cabo del " + inicio.format(FECHA_LARGA) + " al " + fin.format(FECHA_LARGA) + ".";
        }
        LocalDateTime dia = inicio != null ? inicio : fin;
        if (dia != null) {
            return "que se lleva a cabo el " + dia.format(FECHA_LARGA) + ".";
        }
        return "el cual se encuentra actualmente en desarrollo.";
    }

    private void agregarMarco(Document document, Color color) throws DocumentException {
        Rectangle rect = new Rectangle(20, 20, PageSize.A4.getWidth() - 20, PageSize.A4.getHeight() - 20);
        rect.setBorder(Rectangle.BOX);
        rect.setBorderWidth(4f);
        rect.setBorderColor(color);
        document.add(rect);
    }

    private void agregarLogos(Document document) throws DocumentException {
        Image logoIzq = cargarLogo("static/logos/logoizq.png", 90, 90);
        Image logoDer = cargarLogo("static/logos/logoder.png", 90, 90);

        if (logoIzq == null && logoDer == null) {
            return;
        }

        Table tablaLogos = new Table(2, 1);
        tablaLogos.setWidth(100);
        tablaLogos.setBorder(Table.NO_BORDER);
        tablaLogos.setPadding(0);

        Cell celdaIzq = new Cell();
        celdaIzq.setBorder(Cell.NO_BORDER);
        celdaIzq.setHorizontalAlignment(Element.ALIGN_LEFT);
        if (logoIzq != null) celdaIzq.add(logoIzq);

        Cell celdaDer = new Cell();
        celdaDer.setBorder(Cell.NO_BORDER);
        celdaDer.setHorizontalAlignment(Element.ALIGN_RIGHT);
        if (logoDer != null) celdaDer.add(logoDer);

        tablaLogos.addCell(celdaIzq);
        tablaLogos.addCell(celdaDer);

        document.add(tablaLogos);
        document.add(Chunk.NEWLINE);
    }

    private void agregarFirma(Document document) throws DocumentException {
        Font fontFirma = new Font(Font.TIMES_ROMAN, 13, Font.NORMAL);
        Paragraph firma = new Paragraph("___________________________________\nComité Organizador\nSistema de Gestión de Eventos TPW", fontFirma);
        firma.setAlignment(Element.ALIGN_CENTER);
        document.add(firma);
    }

    private Image cargarLogo(String classpathLocation, float maxAncho, float maxAlto) {
        try {
            ClassPathResource resource = new ClassPathResource(classpathLocation);
            if (!resource.exists()) return null;
            try (InputStream is = resource.getInputStream()) {
                Image img = Image.getInstance(is.readAllBytes());
                img.scaleToFit(maxAncho, maxAlto);
                return img;
            }
        } catch (Exception e) {
            return null;
        }
    }
}