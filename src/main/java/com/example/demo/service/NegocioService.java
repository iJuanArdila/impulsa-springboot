package com.example.demo.service;

import com.example.demo.dto.NegocioRequestDTO;
import com.example.demo.dto.NegocioResponseDTO;
import com.example.demo.entity.Negocio;
import com.example.demo.exception.SesionInvalidaException;
import com.example.demo.repository.NegocioRepository;
import com.example.demo.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class NegocioService {

    private final NegocioRepository negocioRepository;
    private final UsuarioRepository usuarioRepository;

    @Transactional(readOnly = true)
    public List<NegocioResponseDTO> listar(Long usuarioId) {
        return negocioRepository.findByUsuarioId(usuarioId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Optional<NegocioResponseDTO> buscarPorId(Long id, Long usuarioId) {
        return negocioRepository.findByIdAndUsuarioId(id, usuarioId).map(this::toResponse);
    }

    @Transactional
    public NegocioResponseDTO crear(NegocioRequestDTO dto, Long usuarioId) {
        Negocio negocio = new Negocio();
        negocio.setUsuario(usuarioRepository.findById(usuarioId).orElseThrow(SesionInvalidaException::new));
        aplicar(negocio, dto);
        return toResponse(negocioRepository.save(negocio));
    }

    @Transactional
    public Optional<NegocioResponseDTO> actualizar(Long id, NegocioRequestDTO dto, Long usuarioId) {
        return negocioRepository.findByIdAndUsuarioId(id, usuarioId).map(negocio -> {
            aplicar(negocio, dto);
            return toResponse(negocioRepository.save(negocio));
        });
    }

    @Transactional
    public boolean eliminar(Long id, Long usuarioId) {
        if (negocioRepository.findByIdAndUsuarioId(id, usuarioId).isEmpty()) {
            return false;
        }
        negocioRepository.deleteById(id);
        negocioRepository.flush();
        return true;
    }

    private void aplicar(Negocio negocio, NegocioRequestDTO dto) {
        negocio.setNombre(dto.nombre());
        negocio.setCategoria(dto.categoria());
        negocio.setDescripcion(dto.descripcion());
        negocio.setDatosContacto(dto.datosContacto());
    }

    private NegocioResponseDTO toResponse(Negocio n) {
        return new NegocioResponseDTO(n.getId(), n.getNombre(), n.getCategoria(),
                n.getDescripcion(), n.getDatosContacto());
    }
}
