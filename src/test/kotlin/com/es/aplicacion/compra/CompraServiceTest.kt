package com.es.aplicacion.compra
import com.es.aplicacion.error.exception.BadRequest
import com.es.aplicacion.model.*
import com.es.aplicacion.repository.CompraRepository
import com.es.aplicacion.repository.LibroRepository
import com.es.aplicacion.repository.UsuarioRepository
import com.es.aplicacion.service.CompraService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.*
import java.util.*

class CompraServiceTest {
    private val compraRepository: CompraRepository = mock()
    private val usuarioRepository: UsuarioRepository = mock()
    private val libroRepository: LibroRepository = mock()

    private val compraService = CompraService(compraRepository, usuarioRepository, libroRepository, mock(), mock())

    private val direccionMock = mock<Direccion>()

    @Test
    fun `obtenerCompras devuelve lista de compras`() {
        val compraList = mutableListOf(
            Compra("user1", listOf(mock()), "2025-06-06", direccionMock)
        )
        whenever(usuarioRepository.findByUsername("user1")).thenReturn(Optional.of(mock()))
        whenever(compraRepository.findByUsuarioName("user1")).thenReturn(compraList)

        val result = compraService.obtenerCompras("user1")

        assertEquals(compraList, result)
    }

    @Test
    fun `obtenerCompras lanza BadRequest si usuario no existe`() {
        whenever(usuarioRepository.findByUsername("user1")).thenReturn(Optional.empty())

        val ex = assertThrows<BadRequest> {
            compraService.obtenerCompras("user1")
        }

        assertEquals("Usuario no existe.", ex.message)
    }

    @Test
    fun `obtenerAllCompras devuelve todas las compras`() {
        val compras = mutableListOf(
            Compra("user1", listOf(mock()), "2025-06-06", direccionMock)
        )
        whenever(compraRepository.findAll()).thenReturn(compras)

        val result = compraService.obtenerAllCompras()

        assertEquals(compras, result)
    }
}
