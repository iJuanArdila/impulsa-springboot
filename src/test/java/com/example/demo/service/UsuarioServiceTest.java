package com.example.demo.service;

import com.example.demo.dto.LoginRequestDTO;
import com.example.demo.dto.UsuarioRequestDTO;
import com.example.demo.exception.EmailAlreadyExistsException;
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
    void elEmailSeGuardaSinEspaciosYEnMinusculas() {
        usuarioService.crear(new UsuarioRequestDTO("Mixto", "  Mixto@Test.COM ", "secreto123"));

        assertTrue(usuarioRepository.findByEmail("mixto@test.com").isPresent());
        assertEquals("mixto@test.com",
                usuarioService.login(new LoginRequestDTO(" MIXTO@test.com", "secreto123")).email());
        assertThrows(EmailAlreadyExistsException.class,
                () -> usuarioService.crear(new UsuarioRequestDTO("Otro", "mixto@TEST.com", "secreto123")));
    }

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

    @Test
    void contrasenasLargasQueSoloDifierenDespuesDelByte72NoSonIguales() {
        // BCrypt solo, ignoraría todo lo que pase de 72 bytes y estas dos darían el mismo hash
        String base = "a".repeat(80);
        usuarioService.crear(new UsuarioRequestDTO("Luis", "luis@test.com", base + "ABC"));

        assertEquals("luis@test.com",
                usuarioService.login(new LoginRequestDTO("luis@test.com", base + "ABC")).email());
        assertThrows(InvalidCredentialsException.class,
                () -> usuarioService.login(new LoginRequestDTO("luis@test.com", base + "XYZ")));
    }

    @Test
    void noPermiteRegistrarDosVecesElMismoEmail() {
        usuarioService.crear(new UsuarioRequestDTO("Eva", "eva@test.com", "secreto123"));

        assertThrows(EmailAlreadyExistsException.class,
                () -> usuarioService.crear(new UsuarioRequestDTO("Otra Eva", "eva@test.com", "otra123")));
    }
}
