package com.es.aplicacion.controller

import com.es.aplicacion.dto.ValoracionRequest
import com.es.aplicacion.dto.ValoracionUpdate
import com.es.aplicacion.model.Usuario
import com.es.aplicacion.model.Valoracion
import com.es.aplicacion.service.ValoracionService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping("/valoracion")
@Tag(name = "Valoraciones", description = "Operaciones relacionadas con valoraciones de libros")
class ValoracionController {

    @Autowired
    private lateinit var valoracionService: ValoracionService

    @Operation(
        summary = "Obtener valoraciones de un libro",
        description = "Devuelve todas las valoraciones asociadas a un libro dado por su ID"
    )
    @GetMapping("/{libro_id}")
    fun getValoraciones(
        @PathVariable(value = "libro_id") libroId: String
    ): ResponseEntity<List<Valoracion>?> {
        return ResponseEntity(valoracionService.gatValoraciones(libroId), HttpStatus.OK)
    }

    @Operation(
        summary = "Añadir una valoración",
        description = "Permite a un usuario autenticado opinar una vez sobre un libro que ha comprado"
    )
    @PostMapping("/add")
    fun addValoracion(
        @RequestBody datos: ValoracionRequest,
        authentication: Authentication
    ): ResponseEntity<String> {
        return ResponseEntity(valoracionService.addValoracion(datos, authentication.name),HttpStatus.CREATED)
    }

    @Operation(
        summary = "Editar una valoración",
        description = "Cambia la nota y el comentario de una valoración propia"
    )
    @PutMapping("/{idValoracion}")
    fun editValoracion(
        @PathVariable(value = "idValoracion") idValoracion: String,
        @RequestBody datos: ValoracionUpdate,
        authentication: Authentication
    ): ResponseEntity<Valoracion> {
        return ResponseEntity(valoracionService.editValoracion(idValoracion, datos, authentication.name), HttpStatus.OK)
    }

    @Operation(
        summary = "Eliminar una valoración",
        description = "Elimina una valoración existente por su ID (solo si pertenece al usuario autenticado)"
    )
    @DeleteMapping("/eliminar/{idValoracion}")
    fun removeValoracion(
        @PathVariable(value = "idValoracion") idValoracion: String,
        authentication: Authentication
    ): ResponseEntity<String> {
        valoracionService.deleteValoracion(idValoracion,authentication)
        return ResponseEntity.noContent().build()
    }

    @Operation(
        summary = "Obtener mis valoraciones",
        description = "Devuelve todas las valoraciones realizadas por el usuario autenticado"
    )
    @GetMapping("/mis-valoraciones")
    fun getMisValoraciones(
        authentication: Authentication
    ): ResponseEntity<List<Valoracion>>{
        val valoraciones = valoracionService.getMisValoraciones(authentication)
        return ResponseEntity(valoraciones,HttpStatus.OK)
    }
}
