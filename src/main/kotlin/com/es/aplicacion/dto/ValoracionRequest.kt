package com.es.aplicacion.dto

import io.swagger.v3.oas.annotations.media.Schema

/** What a client may set in a new review. Author and date come from the session. */
@Schema(description = "Datos para publicar una valoración")
data class ValoracionRequest(
    @Schema(description = "Identificador del libro", example = "6b2d3338557fa1efc0e583a6")
    val libroid: String,

    @Schema(description = "Puntuación de 1 a 5", example = "4")
    val valoracion: Int,

    @Schema(description = "Comentario de 4 a 1000 caracteres", example = "Muy buen libro, lo recomiendo.")
    val comentario: String
)

@Schema(description = "Datos para editar una valoración propia")
data class ValoracionUpdate(
    @Schema(description = "Puntuación de 1 a 5", example = "5")
    val valoracion: Int,

    @Schema(description = "Comentario de 4 a 1000 caracteres", example = "En la segunda lectura me ha gustado más.")
    val comentario: String
)
