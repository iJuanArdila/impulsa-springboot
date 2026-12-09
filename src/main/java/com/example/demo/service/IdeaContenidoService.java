package com.example.demo.service;

import com.example.demo.dto.IdeaContenidoDTO;
import com.example.demo.entity.Negocio;
import com.example.demo.entity.ObjetivoMarketing;
import com.example.demo.entity.Producto;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.exception.SolicitudInvalidaException;
import com.example.demo.repository.NegocioRepository;
import com.example.demo.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.*;

/**
 * Generación de ideas de contenido (RF07 de la propuesta).
 * No usa IA: cada objetivo de marketing tiene plantillas fijas cuyos marcadores
 * ({negocio}, {categoria}, {producto}, {detalle}) se reemplazan con los datos del negocio y del producto.
 */
@Service
@RequiredArgsConstructor
public class IdeaContenidoService {

    private record Plantilla(String formato, String titulo, String texto) {
    }

    // ---- Plantillas predefinidas: tres ideas por objetivo, cada una en un formato distinto ----
    private static final Map<ObjetivoMarketing, List<Plantilla>> PLANTILLAS = Map.of(
            ObjetivoMarketing.AUMENTAR_CONSULTAS, List.of(
                    new Plantilla("Post", "Pregunta abierta sobre {producto}",
                            "¿Tienes dudas sobre {producto}? En {negocio} te asesoramos sin compromiso. "
                                    + "Escríbenos por mensaje directo y te respondemos hoy mismo."),
                    new Plantilla("Historia", "Caja de preguntas",
                            "Abre una caja de preguntas: \"¿Qué quieres saber de {producto}?\". "
                                    + "Responde las mejores en historias e invita a escribir por mensaje para más detalles."),
                    new Plantilla("Reel", "Las 3 preguntas más frecuentes",
                            "Graba un reel corto respondiendo las tres preguntas que más te hacen sobre {producto}. "
                                    + "Cierra con: \"¿Te quedó alguna duda? Escríbenos a {negocio}\".")),
            ObjetivoMarketing.PROMOCIONAR_PRODUCTOS, List.of(
                    new Plantilla("Post", "Presentación de {producto}",
                            "Te presentamos {producto}: {detalle}. Disponible en {negocio}, tu lugar de confianza en {categoria}."),
                    new Plantilla("Reel", "{producto} en acción",
                            "Muestra en menos de 30 segundos cómo se usa o se prepara {producto}. "
                                    + "Termina con el nombre de {negocio} y dónde encontrarlo."),
                    new Plantilla("Carrusel", "Por qué elegir {producto}",
                            "Carrusel de 4 imágenes: 1) foto de {producto}, 2) {detalle}, "
                                    + "3) opinión de un cliente, 4) cómo pedirlo en {negocio}.")),
            ObjetivoMarketing.MEJORAR_INTERACCION, List.of(
                    new Plantilla("Post", "Este o aquel",
                            "¿Con cuál te quedas? Compara {producto} con otra opción de {negocio} y pide que respondan en comentarios."),
                    new Plantilla("Historia", "Encuesta rápida",
                            "Publica una encuesta: \"¿Ya probaste {producto}?\" Sí / Todavía no. "
                                    + "Comparte los resultados al día siguiente."),
                    new Plantilla("Reel", "Detrás de cámaras en {negocio}",
                            "Enseña cómo es un día normal en {negocio}: quién atiende, cómo se prepara {producto}. "
                                    + "Pregunta en el texto qué más les gustaría ver.")),
            ObjetivoMarketing.INCREMENTAR_VENTAS, List.of(
                    new Plantilla("Post", "Oferta por tiempo limitado",
                            "Solo esta semana: {producto} con precio especial en {negocio} ({detalle}). "
                                    + "Escríbenos para apartar el tuyo."),
                    new Plantilla("Historia", "Cuenta regresiva",
                            "Usa el sticker de cuenta regresiva para anunciar que la promoción de {producto} termina pronto. "
                                    + "Agrega un enlace o pide que respondan \"QUIERO\"."),
                    new Plantilla("Reel", "Testimonio de un cliente",
                            "Graba a un cliente contando por qué compra {producto} en {negocio}. "
                                    + "Cierra con el precio y cómo hacer el pedido."))
    );

    private static final Map<ObjetivoMarketing, String> HASHTAG_OBJETIVO = Map.of(
            ObjetivoMarketing.AUMENTAR_CONSULTAS, "#Escribenos",
            ObjetivoMarketing.PROMOCIONAR_PRODUCTOS, "#Novedad",
            ObjetivoMarketing.MEJORAR_INTERACCION, "#Comenta",
            ObjetivoMarketing.INCREMENTAR_VENTAS, "#Promocion"
    );

    private final NegocioRepository negocioRepository;
    private final ProductoRepository productoRepository;

    // El producto es opcional: sin producto, las ideas hablan de los productos del negocio en general
    @Transactional(readOnly = true)
    public List<IdeaContenidoDTO> generarIdeas(Long negocioId, Long usuarioId, Long productoId, ObjetivoMarketing objetivo) {
        Negocio negocio = negocioRepository.findByIdAndUsuarioId(negocioId, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Negocio", negocioId));

        Producto producto = null;
        if (productoId != null) {
            producto = productoRepository.findById(productoId)
                    .orElseThrow(() -> new ResourceNotFoundException("Producto", productoId));
            if (!producto.getNegocio().getId().equals(negocioId)) {
                throw new SolicitudInvalidaException("El producto " + productoId + " no pertenece al negocio " + negocioId);
            }
        }

        Map<String, String> valores = valores(negocio, producto);
        List<String> hashtags = hashtags(negocio, producto, objetivo);

        return PLANTILLAS.get(objetivo).stream()
                .map(p -> new IdeaContenidoDTO(
                        p.formato(),
                        rellenar(p.titulo(), valores),
                        rellenar(p.texto(), valores),
                        hashtags))
                .toList();
    }

    private Map<String, String> valores(Negocio negocio, Producto producto) {
        String detalle = "calidad y atención personalizada";
        if (producto != null && producto.getDescripcion() != null && !producto.getDescripcion().isBlank()) {
            detalle = sinPuntoFinal(producto.getDescripcion().trim());
        }
        return Map.of(
                "{negocio}", negocio.getNombre(),
                "{categoria}", negocio.getCategoria().toLowerCase(),
                "{producto}", producto != null ? producto.getNombre() : "nuestros productos",
                "{detalle}", detalle);
    }

    private static String rellenar(String plantilla, Map<String, String> valores) {
        String texto = plantilla;
        for (Map.Entry<String, String> v : valores.entrySet()) {
            texto = texto.replace(v.getKey(), v.getValue());
        }
        // Si el marcador quedó al inicio (p. ej. "{producto} en acción"), empieza con mayúscula
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }

    private static List<String> hashtags(Negocio negocio, Producto producto, ObjetivoMarketing objetivo) {
        Set<String> etiquetas = new LinkedHashSet<>();
        etiquetas.add(hashtag(negocio.getNombre()));
        etiquetas.add(hashtag(negocio.getCategoria()));
        if (producto != null) {
            etiquetas.add(hashtag(producto.getNombre()));
        }
        etiquetas.add(HASHTAG_OBJETIVO.get(objetivo));
        etiquetas.remove("#");
        return List.copyOf(etiquetas);
    }

    // "Café Central" -> "#CafeCentral": sin tildes, sin espacios ni signos, cada palabra con mayúscula
    static String hashtag(String texto) {
        String sinTildes = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        StringBuilder sb = new StringBuilder("#");
        for (String palabra : sinTildes.split("[^A-Za-z0-9]+")) {
            if (!palabra.isEmpty()) {
                sb.append(Character.toUpperCase(palabra.charAt(0))).append(palabra.substring(1));
            }
        }
        return sb.toString();
    }

    private static String sinPuntoFinal(String texto) {
        return texto.endsWith(".") ? texto.substring(0, texto.length() - 1) : texto;
    }
}
