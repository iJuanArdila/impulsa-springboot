package com.example.demo.service;

import com.example.demo.dto.LoginRequestDTO;
import com.example.demo.dto.UsuarioRequestDTO;
import com.example.demo.exception.InvalidCredentialsException;
import com.example.demo.exception.UserNotFoundException;
import com.example.demo.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class UsuarioServiceTest {

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    void guardaLaContrasenaHasheadaYPermiteLogin() {
        usuarioService.crear(new UsuarioRequestDTO("Ana", "ana@test.com", "secreto123"));

        String guardada = usuarioRepository.findByEmail("ana@test.com").orElseThrow().getPassword();
        assertNotEquals("secreto123", guardada);
        assertTrue(guardada.startsWith("$2"));

        assertEquals("ana@test.com",
                usuarioService.login(new LoginRequestDTO("ana@test.com", "secreto123")).email());
        assertThrows(InvalidCredentialsException.class,
                () -> usuarioService.login(new LoginRequestDTO("ana@test.com", "otra")));
        assertThrows(UserNotFoundException.class,
                () -> usuarioService.login(new LoginRequestDTO("nadie@test.com", "x")));
    }
}
