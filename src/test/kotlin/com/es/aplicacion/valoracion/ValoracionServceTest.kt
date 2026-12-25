package com.es.aplicacion.valoracion

import com.es.aplicacion.dto.LibroDTO
import com.es.aplicacion.dto.ValoracionRequest
import com.es.aplicacion.dto.ValoracionUpdate
import com.es.aplicacion.error.exception.BadRequest
import com.es.aplicacion.error.exception.Conflict
import com.es.aplicacion.error.exception.Forbidden
import com.es.aplicacion.error.exception.NotFound
import com.es.aplicacion.error.exception.UnauthorizedException
import com.es.aplicacion.model.*
import com.es.aplicacion.repository.CompraRepository
import com.es.aplicacion.repository.LibroRepository
import com.es.aplicacion.repository.UsuarioRepository
import com.es.aplicacion.repository.ValoracionRepository
import com.es.aplicacion.service.ValoracionService
import org.springframework.security.core.Authentication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.never
import org.mockito.kotlin.doNothing
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder.on
import java.util.*


@ExtendWith(MockitoExtension::class)
class ValoracionServiceTest {

    @Mock
    lateinit var valoracionRepository: ValoracionRepository
    @Mock lateinit var libroRepository: LibroRepository
    @Mock lateinit var usuarioRepository: UsuarioRepository
    @Mock lateinit var compraRepository: CompraRepository
    val authentication = mock<Authentication>()

    @InjectMocks
    lateinit var valoracionService: ValoracionService


    val libroId = "libro1"
    val usuarioName = "user1"
    val valoracionId = "val1"

    val libroMock = Libro(_id = libroId, valoracionMedia = 0.0)
    val usuarioMock = Usuario(
        _id = null,
        username = "user1",
        email = "user1@gmail.com",
        password = "pass",
        roles = "ROLE_ADMIN"
    )

    val usuarioMockUser = Usuario(
        _id = null,
        username = "user2",
        email = "user2@gmail.com",
        password = "pass"
    )

    val valoracionMock = Valoracion(
        _id = valoracionId,
        usuarioName = usuarioName,
        libroid = libroId,
        valoracion = 5,
        comentario = "Excelente"
    )

    val peticion = ValoracionRequest(libroId, 5, "  Excelente ")

    // A purchase that contains the book, required to be allowed to review it
    val compraConLibro = Compra(
        usuarioName = usuarioName,
        items = listOf(ItemCompra(LibroDTO(libroId, "Libro", 9.99, "EUR"), cantidad = 1)),
        fechaCompra = "2025-01-01",
        direccion = Direccion("Calle", "1", "Huelva", "Huelva")
    )

    @Test
    fun `gatValoraciones retorna lista si libro existe`() {
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.of(libroMock))
        whenever(valoracionRepository.findValoracionesByLibroId(libroId)).thenReturn(Optional.of(listOf(valoracionMock)))

        val result = valoracionService.gatValoraciones(libroId)

        assertNotNull(result)
        assertEquals(1, result!!.size)
        assertEquals(valoracionMock, result[0])
    }

    @Test
    fun `gatValoraciones lanza NotFound si libro no existe`() {
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.empty())

        val ex = assertThrows<NotFound> {
            valoracionService.gatValoraciones(libroId)
        }

        assertEquals("Libro no encontrado.", ex.message)
    }

    @Test
    fun `addValoracion exitoso`() {
        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.of(usuarioMock))
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.of(libroMock))
        whenever(compraRepository.findByUsuarioName(usuarioName)).thenReturn(listOf(compraConLibro))
        whenever(valoracionRepository.findByLibroidAndUsuarioName(libroId, usuarioName)).thenReturn(Optional.empty())

        val msg = valoracionService.addValoracion(peticion, usuarioName)

        assertEquals("Valoración añadida con éxito", msg)
        val guardada = argumentCaptor<Valoracion>()
        verify(valoracionRepository).save(guardada.capture())
        assertEquals(usuarioName, guardada.firstValue.usuarioName)
        assertEquals("Excelente", guardada.firstValue.comentario)
        verify(libroRepository).save(libroMock)
    }


    @Test
    fun `addValoracion lanza BadRequest si usuario no existe`() {
        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.empty())

        val ex = assertThrows<BadRequest> {
            valoracionService.addValoracion(peticion, usuarioName)
        }

        assertEquals("Id Usuario no registrada.", ex.message)
    }

    @Test
    fun `addValoracion lanza BadRequest si libro no existe`() {
        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.of(usuarioMock))
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.empty())

        val ex = assertThrows<BadRequest> {
            valoracionService.addValoracion(peticion, usuarioName)
        }

        assertEquals("Libro no registrado.", ex.message)
    }

    @Test
    fun `addValoracion lanza BadRequest si valoracion o comentario invalidos`() {
        val invalido = peticion.copy(valoracion = -1)
        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.of(usuarioMock))
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.of(libroMock))
        whenever(compraRepository.findByUsuarioName(usuarioName)).thenReturn(listOf(compraConLibro))

        val ex = assertThrows<BadRequest> {
            valoracionService.addValoracion(invalido, usuarioName)
        }
        assertEquals("La nota debe estar entre 1 y 5.", ex.message)

        val invalidoComentario = peticion.copy(comentario = "")
        val ex2 = assertThrows<BadRequest> {
            valoracionService.addValoracion(invalidoComentario, usuarioName)
        }
        assertEquals("El comentario debe tener entre 4 y 1000 caracteres.", ex2.message)
    }

    @Test
    fun `addValoracion lanza Conflict si ya valorado`() {
        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.of(usuarioMock))
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.of(libroMock))
        whenever(compraRepository.findByUsuarioName(usuarioName)).thenReturn(listOf(compraConLibro))
        whenever(valoracionRepository.findByLibroidAndUsuarioName(libroId, usuarioName)).thenReturn(Optional.of(valoracionMock))

        val ex = assertThrows<Conflict> {
            valoracionService.addValoracion(peticion, usuarioName)
        }
        assertEquals("Ya has dado tu valoración a este libro.", ex.message)
    }

    @Test
    fun `deleteValoracion exitoso con admin`() {
        whenever(valoracionRepository.findById(valoracionId)).thenReturn(Optional.of(valoracionMock))
        whenever(usuarioRepository.findByUsername("admin")).thenReturn(Optional.of(usuarioMock))
        whenever(authentication.name).thenReturn("admin")
        // 👇 esta línea es la clave
        whenever(authentication.authorities).thenReturn(listOf(SimpleGrantedAuthority("ROLE_ADMIN")))

        doNothing().whenever(valoracionRepository).deleteById(valoracionId)
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.of(libroMock))

        val msg = valoracionService.deleteValoracion(valoracionId, authentication)

        assertEquals("Valoración eliminada con éxito", msg)
        verify(valoracionRepository).deleteById(valoracionId)
        verify(libroRepository).save(libroMock)
    }


    @Test
    fun `deleteValoracion exitoso con usuario propietario`() {
        whenever(valoracionRepository.findById(valoracionId)).thenReturn(Optional.of(valoracionMock))
        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.of(usuarioMock))
        whenever(authentication.name).thenReturn(usuarioName)
        doNothing().whenever(valoracionRepository).deleteById(valoracionId)
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.of(libroMock))

        val msg = valoracionService.deleteValoracion(valoracionId, authentication)

        assertEquals("Valoración eliminada con éxito", msg)
        verify(valoracionRepository).deleteById(valoracionId)
        verify(libroRepository).save(libroMock)
    }

    @Test
    fun `deleteValoracion lanza UnauthorizedException si no admin ni propietario`() {
        whenever(valoracionRepository.findById(valoracionId)).thenReturn(Optional.of(valoracionMock))
        whenever(usuarioRepository.findByUsername("user2")).thenReturn(Optional.of(usuarioMockUser))
        whenever(authentication.name).thenReturn("user2")
        whenever(authentication.authorities).thenReturn(emptyList())

        val ex = assertThrows<UnauthorizedException> {
            valoracionService.deleteValoracion(valoracionId, authentication)
        }
        assertEquals("Usuario no autorizado.", ex.message)
    }

    @Test
    fun `getMisValoraciones retorna lista`() {
        val authentication = mock<Authentication>()
        whenever(authentication.name).thenReturn(usuarioName)

        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.of(usuarioMock))
        whenever(valoracionRepository.findValoracionByUsuarioName(usuarioName)).thenReturn(Optional.of(listOf(valoracionMock)))

        val result = valoracionService.getMisValoraciones(authentication)

        assertEquals(1, result.size)
        assertEquals(valoracionMock, result[0])
    }


    @Test
    fun `getMisValoraciones lanza NotFound si usuario no existe`() {
        whenever(authentication.name).thenReturn(usuarioName) // ✅ <- aquí
        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.empty())

        val ex = assertThrows<NotFound> {
            valoracionService.getMisValoraciones(authentication)
        }

        assertEquals("Usuario no encontrado.", ex.message)
    }

    private fun puedeOpinar() {
        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.of(usuarioMock))
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.of(libroMock))
        whenever(compraRepository.findByUsuarioName(usuarioName)).thenReturn(listOf(compraConLibro))
    }

    @Test
    fun `la nota va de 1 a 5`() {
        puedeOpinar()

        listOf(0, 6, 900).forEach { nota ->
            assertThrows<BadRequest> { valoracionService.addValoracion(peticion.copy(valoracion = nota), usuarioName) }
        }
        verify(valoracionRepository, never()).save(any())
    }

    @Test
    fun `el comentario no puede ser solo espacios ni pasar de 1000 caracteres`() {
        puedeOpinar()

        listOf("     ", "abc", "a".repeat(1001)).forEach { texto ->
            assertThrows<BadRequest> { valoracionService.addValoracion(peticion.copy(comentario = texto), usuarioName) }
        }
        verify(valoracionRepository, never()).save(any())
    }

    @Test
    fun `no se puede opinar sin haber comprado el libro`() {
        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.of(usuarioMock))
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.of(libroMock))
        whenever(compraRepository.findByUsuarioName(usuarioName)).thenReturn(emptyList())

        val ex = assertThrows<BadRequest> { valoracionService.addValoracion(peticion, usuarioName) }

        assertEquals("Tienes que comprar el libro para comentar.", ex.message)
    }

    @Test
    fun `al editar cambian la nota y el texto, se marca como editada y se recalcula la media`() {
        whenever(valoracionRepository.findById(valoracionId)).thenReturn(Optional.of(valoracionMock))
        whenever(valoracionRepository.save(any<Valoracion>())).thenAnswer { it.arguments[0] }
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.of(libroMock))
        whenever(valoracionRepository.findValoracionesByLibroId(libroId))
            .thenReturn(Optional.of(listOf(valoracionMock.copy(valoracion = 2), valoracionMock.copy(valoracion = 5))))

        val editada = valoracionService.editValoracion(valoracionId, ValoracionUpdate(2, " Peor al releerlo "), usuarioName)

        assertEquals(valoracionMock.copy(valoracion = 2, comentario = "Peor al releerlo", editada = true), editada)
        verify(valoracionRepository).save(editada)
        assertEquals(3.5, libroMock.valoracionMedia)
    }

    @Test
    fun `nadie puede editar la opinion de otra persona`() {
        whenever(valoracionRepository.findById(valoracionId)).thenReturn(Optional.of(valoracionMock))

        assertThrows<Forbidden> {
            valoracionService.editValoracion(valoracionId, ValoracionUpdate(1, "Texto ajeno"), "user2")
        }
        verify(valoracionRepository, never()).save(any())
    }

    @Test
    fun `al editar se aplican los mismos limites`() {
        whenever(valoracionRepository.findById(valoracionId)).thenReturn(Optional.of(valoracionMock))

        assertThrows<BadRequest> {
            valoracionService.editValoracion(valoracionId, ValoracionUpdate(6, "Excelente"), usuarioName)
        }
        verify(valoracionRepository, never()).save(any())
    }

    @Test
    fun `se puede borrar la opinion de un libro que ya no existe`() {
        whenever(authentication.name).thenReturn(usuarioName)
        whenever(usuarioRepository.findByUsername(usuarioName)).thenReturn(Optional.of(usuarioMock))
        whenever(valoracionRepository.findById(valoracionId)).thenReturn(Optional.of(valoracionMock))
        whenever(libroRepository.findById(libroId)).thenReturn(Optional.empty())

        assertEquals("Valoración eliminada con éxito", valoracionService.deleteValoracion(valoracionId, authentication))
    }
}
