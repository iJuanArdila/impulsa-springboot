package com.example.demo.service;

import com.example.demo.dto.IdeaContenidoDTO;
import com.example.demo.entity.Negocio;
import com.example.demo.entity.ObjetivoMarketing;
import com.example.demo.entity.Producto;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.exception.SolicitudInvalidaException;
import com.example.demo.repository.NegocioRepository;
import com.example.demo.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class IdeaContenidoServiceTest {

    @Autowired
    private IdeaContenidoService ideaContenidoService;
    @Autowired
    private NegocioRepository negocioRepository;
    @Autowired
    private ProductoRepository productoRepository;

    private Negocio negocio;
    private Producto torta;

    @BeforeEach
    void datos() {
        negocio = negocio("Café Central", "Cafetería");
        torta = new Producto();
        torta.setNombre("Torta de chocolate");
        torta.setDescripcion("Hecha cada mañana con cacao colombiano.");
        torta.setNegocio(negocio);
        torta = productoRepository.save(torta);
    }

    @Test
    void generaTresIdeasConLosDatosDelNegocioYDelProducto() {
        List<IdeaContenidoDTO> ideas = ideaContenidoService.generarIdeas(
                negocio.getId(), torta.getId(), ObjetivoMarketing.PROMOCIONAR_PRODUCTOS);

        assertEquals(3, ideas.size());
        assertEquals(3, ideas.stream().map(IdeaContenidoDTO::formato).distinct().count());
        IdeaContenidoDTO post = ideas.get(0);
        assertEquals("Presentación de Torta de chocolate", post.titulo());
        assertTrue(post.texto().contains("cacao colombiano. Disponible en Café Central"), post.texto());
        assertTrue(ideas.get(1).titulo().startsWith("Torta de chocolate en acción"));
        assertEquals(List.of("#CafeCentral", "#Cafeteria", "#TortaDeChocolate", "#Novedad"), post.hashtags());
        ideas.forEach(i -> assertFalse(i.texto().contains("{"), "quedó un marcador sin reemplazar: " + i.texto()));
    }

    @Test
    void cadaObjetivoTieneSusPropiasPlantillas() {
        for (ObjetivoMarketing objetivo : ObjetivoMarketing.values()) {
            List<IdeaContenidoDTO> ideas = ideaContenidoService.generarIdeas(negocio.getId(), torta.getId(), objetivo);
            assertEquals(3, ideas.size(), objetivo.name());
            ideas.forEach(i -> assertFalse(i.texto().contains("{") || i.titulo().contains("{"), objetivo.name()));
        }
        String ventas = ideaContenidoService.generarIdeas(negocio.getId(), torta.getId(), ObjetivoMarketing.INCREMENTAR_VENTAS).get(0).titulo();
        String consultas = ideaContenidoService.generarIdeas(negocio.getId(), torta.getId(), ObjetivoMarketing.AUMENTAR_CONSULTAS).get(0).titulo();
        assertNotEquals(ventas, consultas);
    }

    @Test
    void sinProductoHablaDeLosProductosEnGeneral() {
        List<IdeaContenidoDTO> ideas = ideaContenidoService.generarIdeas(
                negocio.getId(), null, ObjetivoMarketing.INCREMENTAR_VENTAS);

        assertTrue(ideas.get(0).texto().contains("nuestros productos"));
        assertEquals(List.of("#CafeCentral", "#Cafeteria", "#Promocion"), ideas.get(0).hashtags());
    }

    @Test
    void rechazaUnProductoDeOtroNegocio() {
        Negocio otro = negocio("Panadería Sol", "Panadería");
        assertThrows(SolicitudInvalidaException.class,
                () -> ideaContenidoService.generarIdeas(otro.getId(), torta.getId(), ObjetivoMarketing.INCREMENTAR_VENTAS));
    }

    @Test
    void negocioInexistenteLanzaNotFound() {
        assertThrows(ResourceNotFoundException.class,
                () -> ideaContenidoService.generarIdeas(-1L, null, ObjetivoMarketing.MEJORAR_INTERACCION));
    }

    @Test
    void elHashtagQuitaTildesYEspacios() {
        assertEquals("#PanaderiaElSol", IdeaContenidoService.hashtag("Panadería el sol!"));
    }

    private Negocio negocio(String nombre, String categoria) {
        Negocio n = new Negocio();
        n.setNombre(nombre);
        n.setCategoria(categoria);
        return negocioRepository.save(n);
    }
}
