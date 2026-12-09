package com.example.demo.service;

import com.example.demo.dto.AnalisisPublicacionDTO;
import com.example.demo.dto.CriterioComparacion;
import com.example.demo.dto.EstadisticasNegocioDTO;
import com.example.demo.dto.RendimientoFormatoDTO;
import com.example.demo.entity.EstadoPublicacion;
import com.example.demo.entity.Metrica;
import com.example.demo.entity.Negocio;
import com.example.demo.entity.ObjetivoMarketing;
import com.example.demo.entity.Publicacion;
import com.example.demo.exception.PeriodoInvalidoException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.repository.MetricaRepository;
import com.example.demo.repository.NegocioRepository;
import com.example.demo.repository.PublicacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Estadísticas, comparación, historial y recomendaciones (RF09 a RF12 de la propuesta).
 * No usa IA: aplica reglas predefinidas sobre las métricas registradas a mano.
 *
 * Una publicación puede tener varias mediciones en el tiempo; cada una es un corte acumulado,
 * así que para analizarla se toma la más reciente (la de mayor id).
 */
@Service
@RequiredArgsConstructor
public class AnalisisService {

    // ---- Reglas predefinidas (umbrales en %) ----
    static final double INTERACCION_BAJA = 1.0;   // menos de 1% de interacciones sobre el alcance
    static final double INTERACCION_ALTA = 3.5;   // 3.5% o más se considera muy buena
    static final double CONVERSION_BAJA = 10.0;   // menos de 1 venta por cada 10 mensajes
    static final double CONVERSION_ALTA = 30.0;   // 3 o más ventas por cada 10 mensajes

    private static final Locale ES = Locale.forLanguageTag("es");

    private final NegocioRepository negocioRepository;
    private final PublicacionRepository publicacionRepository;
    private final MetricaRepository metricaRepository;

    /** Publicación con su medición más reciente (null si no tiene métricas). */
    private record Datos(Publicacion publicacion, Metrica ultima, int mediciones) {

        boolean tieneMetricas() {
            return ultima != null;
        }

        Double tasaInteraccion() {
            return tieneMetricas() ? porcentaje(ultima.getInteracciones(), ultima.getAlcance()) : null;
        }

        Double tasaMensajes() {
            return tieneMetricas() ? porcentaje(ultima.getMensajesRecibidos(), ultima.getAlcance()) : null;
        }

        Double tasaConversion() {
            return tieneMetricas() ? porcentaje(ultima.getVentas(), ultima.getMensajesRecibidos()) : null;
        }
    }

    // ================= Endpoints =================

    // RF11: análisis y recomendaciones de una publicación, comparada con el resto del negocio
    @Transactional(readOnly = true)
    public Optional<AnalisisPublicacionDTO> analizarPublicacion(Long publicacionId, Long usuarioId) {
        return publicacionRepository.findByIdAndNegocioUsuarioId(publicacionId, usuarioId).map(publicacion -> {
            List<Datos> delNegocio = cargar(publicacion.getNegocio().getId(), null, null);
            Datos datos = delNegocio.stream()
                    .filter(d -> d.publicacion().getId().equals(publicacionId))
                    .findFirst().orElseThrow();
            return analizar(datos, delNegocio);
        });
    }

    // RF09 + RF11: resumen del negocio en un periodo y recomendaciones generales
    @Transactional(readOnly = true)
    public EstadisticasNegocioDTO estadisticas(Long negocioId, Long usuarioId, LocalDate desde, LocalDate hasta) {
        Negocio negocio = buscarNegocio(negocioId, usuarioId);
        List<Datos> todas = cargar(negocioId, desde, hasta);
        List<Datos> conMetricas = todas.stream().filter(Datos::tieneMetricas).toList();

        long alcance = sumar(conMetricas, Metrica::getAlcance);
        long interacciones = sumar(conMetricas, Metrica::getInteracciones);
        long mensajes = sumar(conMetricas, Metrica::getMensajesRecibidos);
        long ventas = sumar(conMetricas, Metrica::getVentas);

        AnalisisPublicacionDTO mejor = conMetricas.stream()
                .filter(d -> d.tasaInteraccion() != null)
                .max(Comparator.comparing(Datos::tasaInteraccion))
                .map(d -> analizar(d, todas))
                .orElse(null);

        return new EstadisticasNegocioDTO(negocio.getId(), negocio.getNombre(), desde, hasta,
                todas.size(), conMetricas.size(), alcance, interacciones, mensajes, ventas,
                promedio(conMetricas, Datos::tasaInteraccion), porcentaje(ventas, mensajes),
                mejor, porFormato(conMetricas), recomendacionesNegocio(todas, conMetricas));
    }

    // RF10: publicaciones con métricas ordenadas de mejor a peor según el criterio elegido
    @Transactional(readOnly = true)
    public List<AnalisisPublicacionDTO> comparar(Long negocioId, Long usuarioId, CriterioComparacion criterio,
                                                 LocalDate desde, LocalDate hasta) {
        buscarNegocio(negocioId, usuarioId);
        List<Datos> todas = cargar(negocioId, desde, hasta);
        return todas.stream()
                .filter(Datos::tieneMetricas)
                .map(d -> analizar(d, todas))
                .sorted(Comparator.comparing((AnalisisPublicacionDTO a) -> valor(a, criterio),
                        Comparator.nullsFirst(Comparator.naturalOrder())).reversed())
                .toList();
    }

    // RF12: historial de publicaciones (más recientes primero) con sus métricas y recomendaciones
    @Transactional(readOnly = true)
    public List<AnalisisPublicacionDTO> historial(Long negocioId, Long usuarioId, LocalDate desde, LocalDate hasta) {
        buscarNegocio(negocioId, usuarioId);
        List<Datos> todas = cargar(negocioId, desde, hasta);
        return todas.stream().map(d -> analizar(d, todas)).toList();
    }

    // ================= Carga de datos =================

    // Un negocio de otro usuario responde 404, igual que uno que no existe
    private Negocio buscarNegocio(Long negocioId, Long usuarioId) {
        return negocioRepository.findByIdAndUsuarioId(negocioId, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Negocio", negocioId));
    }

    private List<Datos> cargar(Long negocioId, LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new PeriodoInvalidoException();
        }
        Map<Long, List<Metrica>> metricasPorPublicacion = metricaRepository.findByPublicacionNegocioId(negocioId)
                .stream().collect(Collectors.groupingBy(m -> m.getPublicacion().getId()));

        return publicacionRepository.findByNegocioIdOrderByFechaPrevistaDesc(negocioId).stream()
                .filter(p -> desde == null || !p.getFechaPrevista().isBefore(desde))
                .filter(p -> hasta == null || !p.getFechaPrevista().isAfter(hasta))
                .map(p -> {
                    List<Metrica> mediciones = metricasPorPublicacion.getOrDefault(p.getId(), List.of());
                    Metrica ultima = mediciones.stream().max(Comparator.comparing(Metrica::getId)).orElse(null);
                    return new Datos(p, ultima, mediciones.size());
                })
                .toList();
    }

    // ================= Reglas por publicación =================

    private AnalisisPublicacionDTO analizar(Datos d, List<Datos> contexto) {
        Publicacion p = d.publicacion();
        Metrica m = d.ultima();
        return new AnalisisPublicacionDTO(p.getId(), p.getFechaPrevista(), p.getFormato(), p.getObjetivo().getDescripcion(),
                p.getEstado(), d.mediciones(),
                m == null ? null : m.getAlcance(),
                m == null ? null : m.getInteracciones(),
                m == null ? null : m.getMensajesRecibidos(),
                m == null ? null : m.getVentas(),
                d.tasaInteraccion(), d.tasaMensajes(), d.tasaConversion(),
                rendimiento(d.tasaInteraccion()), recomendacionesPublicacion(d, contexto));
    }

    static String rendimiento(Double tasaInteraccion) {
        if (tasaInteraccion == null) return "SIN_DATOS";
        if (tasaInteraccion < INTERACCION_BAJA) return "BAJO";
        if (tasaInteraccion >= INTERACCION_ALTA) return "ALTO";
        return "MEDIO";
    }

    private List<String> recomendacionesPublicacion(Datos d, List<Datos> contexto) {
        List<String> recs = new ArrayList<>();
        Publicacion p = d.publicacion();

        if (!d.tieneMetricas()) {
            recs.add(p.getEstado() == EstadoPublicacion.PUBLICADA
                    ? "Registra las métricas de esta publicación para poder analizarla."
                    : "Aún no está publicada: cuando la publiques, registra sus métricas para analizarla.");
            return recs;
        }

        Metrica m = d.ultima();
        if (m.getAlcance() == 0) {
            recs.add("La publicación no tuvo alcance: verifica que se haya publicado y prueba otro horario o hashtags locales.");
            return recs;
        }

        double interaccion = d.tasaInteraccion();
        if (interaccion < INTERACCION_BAJA) {
            recs.add("Interacción baja (" + pct(interaccion) + "): prueba un formato más visual, como reel o carrusel, "
                    + "y cierra el texto con una pregunta o un llamado a la acción.");
        } else if (interaccion >= INTERACCION_ALTA) {
            recs.add("Interacción alta (" + pct(interaccion) + "): este contenido conecta con tu público; "
                    + "repite el formato «" + p.getFormato() + "» con otros productos.");
        }

        if (m.getMensajesRecibidos() == 0) {
            recs.add("No llegaron mensajes: agrega un llamado a la acción claro, por ejemplo «escríbenos por WhatsApp» con el número.");
        } else {
            double conversion = d.tasaConversion();
            if (conversion < CONVERSION_BAJA) {
                recs.add("Recibiste " + m.getMensajesRecibidos() + " mensajes pero solo " + m.getVentas()
                        + " ventas (" + pct(conversion) + "): responde más rápido e incluye precio y medios de pago en la publicación.");
            } else if (conversion >= CONVERSION_ALTA) {
                recs.add("Buena conversión (" + pct(conversion) + "): quien escribe termina comprando; "
                        + "el siguiente paso es conseguir más alcance con pauta o colaboraciones.");
            }
        }

        if (p.getObjetivo() == ObjetivoMarketing.INCREMENTAR_VENTAS && m.getVentas() == 0) {
            recs.add("El objetivo era vender y no hubo ventas: muestra el producto, el precio y cómo comprarlo.");
        }

        // Comparación con el resto de publicaciones del negocio
        List<Datos> otras = contexto.stream()
                .filter(o -> o.tieneMetricas() && !o.publicacion().getId().equals(p.getId()))
                .toList();
        if (!otras.isEmpty()) {
            double alcancePromedio = otras.stream().mapToInt(o -> o.ultima().getAlcance()).average().orElse(0);
            Double interaccionPromedio = promedio(otras, Datos::tasaInteraccion);
            if (m.getAlcance() < alcancePromedio * 0.5) {
                recs.add("El alcance (" + m.getAlcance() + ") fue menos de la mitad del promedio de tus otras publicaciones ("
                        + Math.round(alcancePromedio) + "): prueba publicar otro día u hora.");
            }
            if (interaccionPromedio != null && interaccionPromedio > 0 && interaccion > interaccionPromedio * 1.2) {
                recs.add("Superó la interacción promedio de tu negocio (" + pct(interaccion) + " frente a "
                        + pct(interaccionPromedio) + "): úsala como referencia para las siguientes.");
            }
        }

        if (recs.isEmpty()) {
            recs.add("Resultados dentro de lo esperado: mantén la frecuencia de publicación y compárala con las siguientes.");
        }
        return recs;
    }

    // ================= Reglas del negocio =================

    private List<String> recomendacionesNegocio(List<Datos> todas, List<Datos> conMetricas) {
        List<String> recs = new ArrayList<>();
        if (todas.isEmpty()) {
            recs.add("No hay publicaciones en este periodo: planea al menos 2 o 3 por semana en el calendario.");
            return recs;
        }
        if (conMetricas.isEmpty()) {
            recs.add("Registra las métricas de tus publicaciones para obtener recomendaciones.");
        }

        long publicadasSinMetricas = todas.stream()
                .filter(d -> !d.tieneMetricas() && d.publicacion().getEstado() == EstadoPublicacion.PUBLICADA)
                .count();
        if (publicadasSinMetricas > 0 && !conMetricas.isEmpty()) {
            recs.add("Hay " + publicadasSinMetricas + " publicación(es) publicada(s) sin métricas: regístralas para mejorar el análisis.");
        }

        long borradores = todas.stream().filter(d -> d.publicacion().getEstado() == EstadoPublicacion.BORRADOR).count();
        if (borradores > 0) {
            recs.add("Tienes " + borradores + " publicación(es) en borrador: asígnales fecha y prográmalas.");
        }

        List<RendimientoFormatoDTO> formatos = porFormato(conMetricas).stream()
                .filter(f -> f.tasaInteraccionPromedio() != null)
                .toList();
        if (formatos.size() >= 2) {
            RendimientoFormatoDTO mejor = formatos.get(0);
            RendimientoFormatoDTO peor = formatos.get(formatos.size() - 1);
            recs.add("El formato «" + mejor.formato() + "» tiene la mejor interacción promedio ("
                    + pct(mejor.tasaInteraccionPromedio()) + " frente a " + pct(peor.tasaInteraccionPromedio())
                    + " de «" + peor.formato() + "»): dale prioridad.");
        }

        Map<DayOfWeek, Double> porDia = conMetricas.stream()
                .filter(d -> d.tasaInteraccion() != null)
                .collect(Collectors.groupingBy(
                d -> d.publicacion().getFechaPrevista().getDayOfWeek(),
                Collectors.averagingDouble(Datos::tasaInteraccion)));
        if (porDia.size() >= 2) {
            Map.Entry<DayOfWeek, Double> mejorDia = Collections.max(porDia.entrySet(), Map.Entry.comparingByValue());
            recs.add("Tus publicaciones del " + mejorDia.getKey().getDisplayName(TextStyle.FULL, ES)
                    + " tienen la mejor interacción promedio (" + pct(mejorDia.getValue())
                    + "): programa ese día las más importantes.");
        }

        long mensajes = sumar(conMetricas, Metrica::getMensajesRecibidos);
        long ventas = sumar(conMetricas, Metrica::getVentas);
        Double conversion = porcentaje(ventas, mensajes);
        if (conversion != null && conversion < CONVERSION_BAJA) {
            recs.add("En general los mensajes se convierten poco en ventas (" + pct(conversion)
                    + "): revisa tus tiempos de respuesta y cómo presentas los precios.");
        }

        Double interaccion = promedio(conMetricas, Datos::tasaInteraccion);
        if (interaccion != null && interaccion < INTERACCION_BAJA) {
            recs.add("La interacción promedio es baja (" + pct(interaccion)
                    + "): publica contenido que invite a participar, como encuestas, preguntas o sorteos.");
        }
        return recs;
    }

    // Formatos ordenados de mayor a menor interacción promedio ("Reel" y "reel " cuentan como el mismo)
    private List<RendimientoFormatoDTO> porFormato(List<Datos> conMetricas) {
        Map<String, List<Datos>> grupos = conMetricas.stream().collect(Collectors.groupingBy(
                d -> d.publicacion().getFormato().trim().toLowerCase(ES), LinkedHashMap::new, Collectors.toList()));
        return grupos.values().stream()
                .map(g -> new RendimientoFormatoDTO(g.get(0).publicacion().getFormato().trim(), g.size(),
                        promedio(g, Datos::tasaInteraccion), sumar(g, Metrica::getVentas)))
                .sorted(Comparator.comparing(RendimientoFormatoDTO::tasaInteraccionPromedio,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    // ================= Utilidades =================

    private static Double valor(AnalisisPublicacionDTO a, CriterioComparacion criterio) {
        return switch (criterio) {
            case ALCANCE -> toDouble(a.alcance());
            case INTERACCIONES -> toDouble(a.interacciones());
            case MENSAJES -> toDouble(a.mensajesRecibidos());
            case VENTAS -> toDouble(a.ventas());
            case TASA_INTERACCION -> a.tasaInteraccion();
            case TASA_CONVERSION -> a.tasaConversion();
        };
    }

    private static Double toDouble(Integer n) {
        return n == null ? null : n.doubleValue();
    }

    private static long sumar(List<Datos> datos, Function<Metrica, Integer> campo) {
        return datos.stream().mapToLong(d -> campo.apply(d.ultima())).sum();
    }

    private static Double promedio(List<Datos> datos, Function<Datos, Double> campo) {
        OptionalDouble media = datos.stream().map(campo).filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue).average();
        return media.isPresent() ? redondear(media.getAsDouble()) : null;
    }

    // parte / total en %, con un decimal; null si el total es 0 (no se puede dividir)
    private static Double porcentaje(long parte, long total) {
        return total == 0 ? null : redondear(parte * 100.0 / total);
    }

    private static double redondear(double valor) {
        return Math.round(valor * 10) / 10.0;
    }

    private static String pct(double valor) {
        return String.format(ES, "%.1f%%", valor);
    }
}
