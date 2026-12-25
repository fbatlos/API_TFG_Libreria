package com.es.aplicacion.service

import com.es.aplicacion.dto.ValoracionRequest
import com.es.aplicacion.dto.ValoracionUpdate
import com.es.aplicacion.error.exception.BadRequest
import com.es.aplicacion.error.exception.Conflict
import com.es.aplicacion.error.exception.Forbidden
import com.es.aplicacion.error.exception.NotFound
import com.es.aplicacion.error.exception.UnauthorizedException
import com.es.aplicacion.model.Valoracion
import com.es.aplicacion.repository.CompraRepository
import com.es.aplicacion.repository.LibroRepository
import com.es.aplicacion.repository.UsuarioRepository
import com.es.aplicacion.repository.ValoracionRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime

@Service
class ValoracionService(
    private val valoracionRepository: ValoracionRepository,
    private val libroRepository: LibroRepository,
    private val usuarioRepository: UsuarioRepository,
    private val compraRepository: CompraRepository
) {

    fun gatValoraciones(libroId: String): List<Valoracion>? {
        libroRepository.findById(libroId).orElseThrow { NotFound("Libro no encontrado.") }

        return valoracionRepository.findValoracionesByLibroId(libroId)
            .orElseThrow { BadRequest("Libro no encontrado.") }
    }

    /** [usuarioName] comes from the session, never from the request body. */
    fun addValoracion(datos: ValoracionRequest, usuarioName: String): String {
        usuarioRepository.findByUsername(usuarioName)
            .orElseThrow { BadRequest("Id Usuario no registrada.") }

        val libro = libroRepository.findById(datos.libroid)
            .orElseThrow { BadRequest("Libro no registrado.") }

        val comprado = compraRepository.findByUsuarioName(usuarioName)
            .any { compra -> compra.items.any { it.libro._id == datos.libroid } }

        if (!comprado) {
            throw BadRequest("Tienes que comprar el libro para comentar.")
        }

        val comentario = validar(datos.valoracion, datos.comentario)

        val yaValorado = valoracionRepository.findByLibroidAndUsuarioName(datos.libroid, usuarioName).isPresent

        if (yaValorado) {
            throw Conflict("Ya has dado tu valoración a este libro.")
        }

        valoracionRepository.save(Valoracion(null, datos.libroid, usuarioName, datos.valoracion, comentario))
        actualizarMediaLibro(libro._id!!)

        return "Valoración añadida con éxito"
    }

    fun editValoracion(valoracionId: String, datos: ValoracionUpdate, usuarioName: String): Valoracion {
        val valoracion = valoracionRepository.findById(valoracionId)
            .orElseThrow { NotFound("Valoración no encontrada.") }

        if (valoracion.usuarioName != usuarioName) {
            throw Forbidden("Solo puedes editar tus propias valoraciones.")
        }

        val comentario = validar(datos.valoracion, datos.comentario)
        val editada = valoracionRepository.save(
            valoracion.copy(valoracion = datos.valoracion, comentario = comentario, editada = true)
        )
        actualizarMediaLibro(valoracion.libroid)

        return editada
    }

    fun deleteValoracion(valoracionId: String, authentication: Authentication): String {

        val usuario = usuarioRepository.findByUsername(authentication.name)
            .orElseThrow { BadRequest("Usuario no registrado.") }

        val valoracion = valoracionRepository.findById(valoracionId)
            .orElseThrow { BadRequest("Valoracion no encontrada.") }

        if (valoracion.usuarioName != usuario.username &&
            !authentication.authorities.contains(SimpleGrantedAuthority("ROLE_ADMIN"))
        ) {
            throw UnauthorizedException("Usuario no autorizado.")
        }

        valoracionRepository.deleteById(valoracionId)
        actualizarMediaLibro(valoracion.libroid)

        return "Valoración eliminada con éxito"
    }

    fun getMisValoraciones(authentication: Authentication): List<Valoracion> {
        usuarioRepository.findByUsername(authentication.name)
            .orElseThrow { NotFound("Usuario no encontrado.") }

        return valoracionRepository.findValoracionByUsuarioName(authentication.name)
            .get()
    }

    /** Returns the comment without surrounding spaces. */
    private fun validar(nota: Int, comentario: String): String {
        if (nota !in NOTAS) {
            throw BadRequest("La nota debe estar entre ${NOTAS.first} y ${NOTAS.last}.")
        }
        val texto = comentario.trim()
        if (texto.length !in LARGO_COMENTARIO) {
            throw BadRequest("El comentario debe tener entre ${LARGO_COMENTARIO.first} y ${LARGO_COMENTARIO.last} caracteres.")
        }
        return texto
    }

    /** The book may have been removed from the catalog since it was reviewed. */
    private fun actualizarMediaLibro(libroId: String) {
        val libro = libroRepository.findById(libroId).orElse(null) ?: return

        val valoraciones = valoracionRepository.findValoracionesByLibroId(libroId).orElse(emptyList())

        val media = if (valoraciones.isNotEmpty()) {
            valoraciones.map { it.valoracion }.average()
        } else {
            0.0
        }

        libro.valoracionMedia = BigDecimal(media).setScale(2, RoundingMode.HALF_UP).toDouble()
        libroRepository.save(libro)
    }

    private companion object {
        val NOTAS = 1..5
        val LARGO_COMENTARIO = 4..1000
    }
}
