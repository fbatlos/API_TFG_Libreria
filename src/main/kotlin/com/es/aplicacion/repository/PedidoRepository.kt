package com.es.aplicacion.repository

import com.es.aplicacion.model.Pedido
import org.springframework.data.mongodb.repository.MongoRepository
import org.springframework.stereotype.Repository

@Repository
interface PedidoRepository : MongoRepository<Pedido, String> {
    fun findByUsuarioName(usuarioName: String): List<Pedido>
}
