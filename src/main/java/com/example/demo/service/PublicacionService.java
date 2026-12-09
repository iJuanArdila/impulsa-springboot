package com.example.demo.service;

import com.example.demo.dto.PublicacionRequestDTO;
import com.example.demo.dto.PublicacionResponseDTO;
import com.example.demo.entity.EstadoPublicacion;
import com.example.demo.entity.Publicacion;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.exception.SolicitudInvalidaException;
import com.example.demo.repository.MetricaRepository;
import com.example.demo.repository.NegocioRepository;
import com.example.demo.repository.PublicacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PublicacionService {

    private final PublicacionRepository publicacionRepository;
    private final NegocioRepository negocioRepository;
    private final MetricaRepository metricaRepository;

    @Transactional(readOnly = true)
    public List<PublicacionResponseDTO> listar(Long usuarioId) {
        return publicacionRepository.findByNegocioUsuarioId(usuarioId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Optional<PublicacionResponseDTO> buscarPorId(Long id, Long usuarioId) {
        return publicacionRepository.findByIdAndNegocioUsuarioId(id, usuarioId).map(this::toResponse);
    }

    @Transactional
    public PublicacionResponseDTO crear(PublicacionRequestDTO dto, Long usuarioId) {
        Publicacion publicacion = new Publicacion();
        aplicar(publicacion, dto, usuarioId);
        return toResponse(publicacionRepository.save(publicacion));
    }

    @Transactional
    public Optional<PublicacionResponseDTO> actualizar(Long id, PublicacionRequestDTO dto, Long usuarioId) {
        return publicacionRepository.findByIdAndNegocioUsuarioId(id, usuarioId).map(publicacion -> {
            aplicar(publicacion, dto, usuarioId);
            return toResponse(publicacionRepository.save(publicacion));
        });
    }

    @Transactional
    public boolean eliminar(Long id, Long usuarioId) {
        if (publicacionRepository.findByIdAndNegocioUsuarioId(id, usuarioId).isEmpty()) {
            return false;
        }
        publicacionRepository.deleteById(id);
        publicacionRepository.flush();
        return true;
    }

    // El negocio o la publicación indicados deben ser del usuario; si no, responde 404 como si no existieran
    private void aplicar(Publicacion publicacion, PublicacionRequestDTO dto, Long usuarioId) {
        validarEstado(publicacion, dto);
        publicacion.setFechaPrevista(dto.fechaPrevista());
        publicacion.setFormato(dto.formato());
        publicacion.setObjetivo(dto.objetivo());
        publicacion.setEstado(dto.estado());
        publicacion.setNegocio(negocioRepository.findByIdAndUsuarioId(dto.negocioId(), usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Negocio", dto.negocioId())));
    }

    // Reglas del ciclo de vida: programar (BORRADOR/PROGRAMADA) o registrar una ya subida (PUBLICADA)
    private void validarEstado(Publicacion publicacion, PublicacionRequestDTO dto) {
        if (dto.estado() == EstadoPublicacion.PUBLICADA && dto.fechaPrevista().isAfter(LocalDate.now())) {
            throw new SolicitudInvalidaException("Una publicación PUBLICADA no puede tener fecha futura; "
                    + "si aún no se ha subido, guárdala como PROGRAMADA");
        }
        if (publicacion.getId() != null && dto.estado() != EstadoPublicacion.PUBLICADA
                && metricaRepository.existsByPublicacionId(publicacion.getId())) {
            throw new SolicitudInvalidaException("La publicación ya tiene métricas registradas: debe seguir como PUBLICADA");
        }
    }

    private PublicacionResponseDTO toResponse(Publicacion p) {
        return new PublicacionResponseDTO(p.getId(), p.getFechaPrevista(), p.getFormato(),
                p.getObjetivo(), p.getEstado(), p.getNegocio().getId());
    }
}
