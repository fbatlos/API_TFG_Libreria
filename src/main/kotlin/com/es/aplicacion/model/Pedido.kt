package com.es.aplicacion.model

import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document

enum class EstadoPedido { PENDIENTE, COMPLETADO }

/** Order stored when the checkout starts, so the payment can be verified later without trusting the client. */
@Document("Pedidos")
data class Pedido(
    @Id
    val sessionId: String,
    val usuarioName: String,
    val compra: Compra,
    val estado: EstadoPedido = EstadoPedido.PENDIENTE
)
