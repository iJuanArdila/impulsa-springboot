package com.example.demo.service;

import com.example.demo.dto.AnalisisPublicacionDTO;
import com.example.demo.dto.CriterioComparacion;
import com.example.demo.dto.EstadisticasNegocioDTO;
import com.example.demo.entity.*;
import com.example.demo.exception.PeriodoInvalidoException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.repository.MetricaRepository;
import com.example.demo.repository.NegocioRepository;
import com.example.demo.repository.PublicacionRepository;
import com.example.demo.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Cada test corre en una transacción que se revierte al final, así los datos no se mezclan
@SpringBootTest
@Transactional
class AnalisisServiceTest {

    @Autowired
    private AnalisisService analisisService;
    @Autowired
    private NegocioRepository negocioRepository;
    @Autowired
    private PublicacionRepository publicacionRepository;
    @Autowired
    private MetricaRepository metricaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;

    private Usuario duenio;
    private Negocio negocio;
    private Publicacion reel;      // lunes: buena interacción y buena conversión
    private Publicacion post;      // miércoles: interacción baja y sin ventas
    private Publicacion borrador;  // viernes: sin métricas

    @BeforeEach
    void datos() {
        duenio = usuario("duenio@test.com");
        negocio = new Negocio();
        negocio.setUsuario(duenio);
        negocio.setNombre("Café Central");
        negocio.setCategoria("Cafetería");
        negocio = negocioRepository.save(negocio);

        reel = publicacion("2026-11-02", "Reel", ObjetivoMarketing.PROMOCIONAR_PRODUCTOS, EstadoPublicacion.PUBLICADA);
        post = publicacion("2026-11-04", "Post", ObjetivoMarketing.INCREMENTAR_VENTAS, EstadoPublicacion.PUBLICADA);
        borrador = publicacion("2026-11-20", "Historia", ObjetivoMarketing.PROMOCIONAR_PRODUCTOS, EstadoPublicacion.BORRADOR);

        metrica(reel, 500, 10, 5, 1);    // primera medición (más antigua)
        metrica(reel, 1000, 50, 20, 8);  // medición más reciente: 5% interacción, 40% conversión
        metrica(post, 1000, 5, 10, 0);   // 0.5% interacción, 0% conversión
    }

    @Test
    void analizaUnaPublicacionConSuMedicionMasReciente() {
        AnalisisPublicacionDTO a = analisisService.analizarPublicacion(reel.getId(), duenio.getId()).orElseThrow();

        assertEquals(2, a.mediciones());
        assertEquals(1000, a.alcance());
        assertEquals(5.0, a.tasaInteraccion());
        assertEquals(2.0, a.tasaMensajes());
        assertEquals(40.0, a.tasaConversion());
        assertEquals("ALTO", a.rendimiento());
        assertTrue(contiene(a.recomendaciones(), "Interacción alta"));
        assertTrue(contiene(a.recomendaciones(), "Buena conversión"));
    }

    @Test
    void recomiendaMejorasCuandoLaPublicacionRindeMal() {
        AnalisisPublicacionDTO a = analisisService.analizarPublicacion(post.getId(), duenio.getId()).orElseThrow();

        assertEquals("BAJO", a.rendimiento());
        assertTrue(contiene(a.recomendaciones(), "Interacción baja"));
        assertTrue(contiene(a.recomendaciones(), "solo 0 ventas"));
        assertTrue(contiene(a.recomendaciones(), "El objetivo era vender"));
    }

    @Test
    void publicacionSinMetricasPideRegistrarlas() {
        AnalisisPublicacionDTO a = analisisService.analizarPublicacion(borrador.getId(), duenio.getId()).orElseThrow();

        assertEquals("SIN_DATOS", a.rendimiento());
        assertNull(a.tasaInteraccion());
        assertTrue(contiene(a.recomendaciones(), "Aún no está publicada"));
        assertTrue(analisisService.analizarPublicacion(999_999L, duenio.getId()).isEmpty());
        // Otro usuario no puede ver la publicación aunque conozca su id
        assertTrue(analisisService.analizarPublicacion(reel.getId(), usuario("otro@test.com").getId()).isEmpty());
    }

    @Test
    void estadisticasDelNegocio() {
        EstadisticasNegocioDTO e = analisisService.estadisticas(negocio.getId(), duenio.getId(), null, null);

        assertEquals(3, e.publicaciones());
        assertEquals(2, e.publicacionesConMetricas());
        assertEquals(2000, e.alcanceTotal());
        assertEquals(55, e.interaccionesTotal());
        assertEquals(30, e.mensajesTotal());
        assertEquals(8, e.ventasTotal());
        assertEquals(2.8, e.tasaInteraccionPromedio()); // (5.0 + 0.5) / 2 = 2.75
        assertEquals(26.7, e.tasaConversionPromedio()); // 8 / 30
        assertEquals(reel.getId(), e.mejorPublicacion().publicacionId());
        assertEquals("Reel", e.porFormato().get(0).formato());
        assertTrue(contiene(e.recomendaciones(), "El formato «Reel»"));
        assertTrue(contiene(e.recomendaciones(), "del lunes"));
        assertTrue(contiene(e.recomendaciones(), "1 publicación(es) en borrador"));
    }

    @Test
    void filtraPorPeriodo() {
        EstadisticasNegocioDTO e = analisisService.estadisticas(negocio.getId(), duenio.getId(),
                LocalDate.parse("2026-11-03"), LocalDate.parse("2026-11-30"));

        assertEquals(2, e.publicaciones()); // queda fuera el reel del 2 de noviembre
        assertEquals(1000, e.alcanceTotal());
        assertThrows(PeriodoInvalidoException.class, () -> analisisService.estadisticas(negocio.getId(), duenio.getId(),
                LocalDate.parse("2026-12-01"), LocalDate.parse("2026-11-01")));
        assertThrows(ResourceNotFoundException.class, () -> analisisService.estadisticas(999_999L, duenio.getId(), null, null));
        Long otro = usuario("otro@test.com").getId();
        assertThrows(ResourceNotFoundException.class, () -> analisisService.estadisticas(negocio.getId(), otro, null, null));
    }

    @Test
    void comparaPublicacionesSegunElCriterio() {
        List<AnalisisPublicacionDTO> ranking = analisisService.comparar(negocio.getId(), duenio.getId(), CriterioComparacion.VENTAS, null, null);

        assertEquals(List.of(reel.getId(), post.getId()), ranking.stream().map(AnalisisPublicacionDTO::publicacionId).toList());
        assertEquals(post.getId(), analisisService.comparar(negocio.getId(), duenio.getId(), CriterioComparacion.MENSAJES, null, null)
                .get(1).publicacionId());
    }

    @Test
    void historialIncluyeTodasDesdeLaMasReciente() {
        List<AnalisisPublicacionDTO> historial = analisisService.historial(negocio.getId(), duenio.getId(), null, null);

        assertEquals(List.of(borrador.getId(), post.getId(), reel.getId()),
                historial.stream().map(AnalisisPublicacionDTO::publicacionId).toList());
    }

    private Publicacion publicacion(String fecha, String formato, ObjetivoMarketing objetivo, EstadoPublicacion estado) {
        Publicacion p = new Publicacion();
        p.setFechaPrevista(LocalDate.parse(fecha));
        p.setFormato(formato);
        p.setObjetivo(objetivo);
        p.setEstado(estado);
        p.setNegocio(negocio);
        return publicacionRepository.save(p);
    }

    private void metrica(Publicacion p, int alcance, int interacciones, int mensajes, int ventas) {
        Metrica m = new Metrica();
        m.setAlcance(alcance);
        m.setInteracciones(interacciones);
        m.setMensajesRecibidos(mensajes);
        m.setVentas(ventas);
        m.setPublicacion(p);
        metricaRepository.save(m);
    }

    private static boolean contiene(List<String> textos, String fragmento) {
        return textos.stream().anyMatch(t -> t.contains(fragmento));
    }

    // Dueño de los negocios de prueba
    private Usuario usuario(String email) {
        Usuario u = new Usuario();
        u.setNombre("Dueño");
        u.setEmail(email);
        u.setPassword("hash");
        return usuarioRepository.save(u);
    }
}
