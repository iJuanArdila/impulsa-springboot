package com.example.demo.service;

import com.example.demo.dto.MetricaRequestDTO;
import com.example.demo.dto.MetricaResponseDTO;
import com.example.demo.entity.EstadoPublicacion;
import com.example.demo.entity.Metrica;
import com.example.demo.entity.Publicacion;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.exception.SolicitudInvalidaException;
import com.example.demo.repository.MetricaRepository;
import com.example.demo.repository.PublicacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MetricaService {

    private final MetricaRepository metricaRepository;
    private final PublicacionRepository publicacionRepository;

    @Transactional(readOnly = true)
    public List<MetricaResponseDTO> listar(Long usuarioId) {
        return metricaRepository.findByPublicacionNegocioUsuarioId(usuarioId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Optional<MetricaResponseDTO> buscarPorId(Long id, Long usuarioId) {
        return metricaRepository.findByIdAndPublicacionNegocioUsuarioId(id, usuarioId).map(this::toResponse);
    }

    @Transactional
    public MetricaResponseDTO crear(MetricaRequestDTO dto, Long usuarioId) {
        Metrica metrica = new Metrica();
        aplicar(metrica, dto, usuarioId);
        return toResponse(metricaRepository.save(metrica));
    }

    @Transactional
    public Optional<MetricaResponseDTO> actualizar(Long id, MetricaRequestDTO dto, Long usuarioId) {
        return metricaRepository.findByIdAndPublicacionNegocioUsuarioId(id, usuarioId).map(metrica -> {
            aplicar(metrica, dto, usuarioId);
            return toResponse(metricaRepository.save(metrica));
        });
    }

    @Transactional
    public boolean eliminar(Long id, Long usuarioId) {
        if (metricaRepository.findByIdAndPublicacionNegocioUsuarioId(id, usuarioId).isEmpty()) {
            return false;
        }
        metricaRepository.deleteById(id);
        return true;
    }

    // El negocio o la publicación indicados deben ser del usuario; si no, responde 404 como si no existieran
    private void aplicar(Metrica metrica, MetricaRequestDTO dto, Long usuarioId) {
        metrica.setAlcance(dto.alcance());
        metrica.setInteracciones(dto.interacciones());
        metrica.setMensajesRecibidos(dto.mensajesRecibidos());
        metrica.setVentas(dto.ventas());
        Publicacion publicacion = publicacionRepository.findByIdAndNegocioUsuarioId(dto.publicacionId(), usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Publicacion", dto.publicacionId()));
        // Un video o post que todavía no se ha subido no puede tener alcance, interacciones ni ventas
        if (publicacion.getEstado() != EstadoPublicacion.PUBLICADA) {
            throw new SolicitudInvalidaException("Solo se pueden registrar métricas de publicaciones PUBLICADAS; "
                    + "la publicación " + publicacion.getId() + " está " + publicacion.getEstado());
        }
        metrica.setPublicacion(publicacion);
    }

    private MetricaResponseDTO toResponse(Metrica m) {
        return new MetricaResponseDTO(m.getId(), m.getAlcance(), m.getInteracciones(),
                m.getMensajesRecibidos(), m.getVentas(), m.getPublicacion().getId());
    }
}
