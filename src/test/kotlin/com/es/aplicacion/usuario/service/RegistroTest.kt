package com.es.aplicacion.usuario.service

import com.es.aplicacion.dto.UsuarioRegisterDTO
import com.es.aplicacion.model.Usuario
import com.es.aplicacion.repository.AvatarRepository
import com.es.aplicacion.repository.LibroRepository
import com.es.aplicacion.repository.UsuarioRepository
import com.es.aplicacion.service.ExternalApiService
import com.es.aplicacion.service.UsuarioService
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder
import org.springframework.security.crypto.password.PasswordEncoder
import java.util.*

@ExtendWith(MockitoExtension::class)
class RegistroTest {
    @Mock
    lateinit var usuarioRepository: UsuarioRepository

    @Mock
    lateinit var passwordEncoder: PasswordEncoder

    @Mock
    lateinit var libroRepository: LibroRepository

    @Mock
    lateinit var apiService: ExternalApiService

    @Mock
    lateinit var avatarRepository: AvatarRepository

    @InjectMocks
    lateinit var usuarioService: UsuarioService

    @Test
    fun `el registro publico no puede crear administradores`() {
        val json = """{"username":"ana","email":"ana@example.com","password":"clave","passwordRepeat":"clave","rol":"ADMIN"}"""
        val dto = Jackson2ObjectMapperBuilder.json().build<ObjectMapper>()
            .readValue<UsuarioRegisterDTO>(json)
        whenever(usuarioRepository.findByUsername("ana")).thenReturn(Optional.empty())
        whenever(usuarioRepository.findByEmail("ana@example.com")).thenReturn(Optional.empty())
        whenever(passwordEncoder.encode(any())).thenReturn("hash")

        val respuesta = usuarioService.insertUser(dto)

        val guardado = argumentCaptor<Usuario>()
        verify(usuarioRepository).save(guardado.capture())
        assertEquals("USER", guardado.firstValue.roles)
        assertEquals("USER", respuesta.rol)
    }
}
