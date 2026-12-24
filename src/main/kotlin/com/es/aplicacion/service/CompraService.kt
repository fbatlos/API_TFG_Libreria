package com.es.aplicacion.service

import com.es.aplicacion.dto.LibroDTO
import com.es.aplicacion.error.exception.BadRequest
import com.es.aplicacion.error.exception.NotFound
import com.es.aplicacion.model.Compra
import com.es.aplicacion.model.EstadoPedido
import com.es.aplicacion.model.ItemCompra
import com.es.aplicacion.model.Pedido
import com.es.aplicacion.model.TipoStock
import com.es.aplicacion.repository.CompraRepository
import com.es.aplicacion.repository.LibroRepository
import com.es.aplicacion.repository.PedidoRepository
import com.es.aplicacion.repository.UsuarioRepository
import com.stripe.model.checkout.Session
import org.slf4j.LoggerFactory
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Service
import java.time.LocalDateTime

@Service
class CompraService(
    private val compraRepository: CompraRepository,
    private val usuarioRepository: UsuarioRepository,
    private val libroRepository: LibroRepository,
    private val pedidoRepository: PedidoRepository,
    private val paymentService: PaymentService
) {
    private val logger = LoggerFactory.getLogger(CompraService::class.java)

    /** Only book ids, quantities and address are taken from the client. Prices and owner are set here. */
    fun crearCheckout(compra: Compra, usuarioName: String): Session {
        usuarioRepository.findByUsername(usuarioName).orElseThrow { BadRequest("Usuario no existe.") }

        if (compra.items.isEmpty()) {
            throw BadRequest("La compra no puede estar vacia.")
        }
        if (compra.items.any { it.cantidad <= 0 }) {
            throw BadRequest("La cantidad debe ser mayor que 0.")
        }

        val cantidades = compra.items.groupBy { it.libro._id }.mapValues { (_, items) -> items.sumOf { it.cantidad } }
        val items = cantidades.map { (libroId, cantidad) -> crearItem(libroId, cantidad) }
        val compraValidada = Compra(usuarioName, items, LocalDateTime.now().toString(), compra.direccion)

        val session = paymentService.crearCheckoutSession(compraValidada)
        pedidoRepository.save(Pedido(session.id, usuarioName, compraValidada))
        return session
    }

    /** Safe to call more than once: each paid order is registered a single time. */
    fun confirmarPago(usuarioName: String) {
        val pedidos = pedidoRepository.findByUsuarioName(usuarioName)
        val pagados = pedidos.filter {
            it.estado == EstadoPedido.PENDIENTE && paymentService.obtenerEstadoPago(it.sessionId) == PAGADO
        }

        pagados.forEach { completarPedido(it) }

        val ultimoPedido = pedidos.maxByOrNull { it.compra.fechaCompra }
        if (pagados.isEmpty() && ultimoPedido?.estado != EstadoPedido.COMPLETADO) {
            throw BadRequest("El pago no se ha completado.")
        }
    }

    fun obtenerEstadoPago(sessionId: String, usuarioName: String): String {
        pedidoRepository.findById(sessionId)
            .filter { it.usuarioName == usuarioName }
            .orElseThrow { NotFound("Pago no encontrado.") }

        return paymentService.obtenerEstadoPago(sessionId)
    }

    fun obtenerCompras(usuarioName: String): MutableList<Compra> {
        usuarioRepository.findByUsername(usuarioName).orElseThrow { BadRequest("Usuario no existe.") }
        return compraRepository.findByUsuarioName(usuarioName).toMutableList()
    }

    fun obtenerAllCompras(): MutableList<Compra> {
        return compraRepository.findAll()
    }

    private fun crearItem(libroId: String?, cantidad: Int): ItemCompra {
        val libro = libroId?.let { libroRepository.findById(it).orElse(null) }
            ?: throw NotFound("Libro no encontrado.")
        val precio = libro.precio ?: throw BadRequest("El libro ${libro.titulo} no tiene precio.")

        if (libro.stock.numero < cantidad) {
            throw BadRequest("Stock insuficiente para ${libro.titulo}. Stock actual: ${libro.stock.numero}")
        }
        return ItemCompra(LibroDTO(libro._id, libro.titulo.orEmpty(), precio, libro.moneda ?: "EUR"), cantidad)
    }

    private fun completarPedido(pedido: Pedido) {
        try {
            // Unique key on the session id: if two requests arrive at once, only one gets past this line.
            compraRepository.insert(pedido.compra.apply { id = pedido.sessionId })
            pedido.compra.items.forEach { descontarStock(it) }
        } catch (e: DuplicateKeyException) {
            logger.info("Pedido {} ya registrado", pedido.sessionId)
        }
        pedidoRepository.save(pedido.copy(estado = EstadoPedido.COMPLETADO))
    }

    /** The customer has already paid, so a lack of stock is logged instead of rejecting the purchase. */
    private fun descontarStock(item: ItemCompra) {
        val libro = item.libro._id?.let { libroRepository.findById(it).orElse(null) }
        if (libro == null || libro.stock.numero < item.cantidad) {
            logger.warn("Compra pagada sin stock suficiente: libro {}, cantidad {}", item.libro._id, item.cantidad)
        }
        if (libro == null) return

        libro.stock.numero = maxOf(0, libro.stock.numero - item.cantidad)
        if (libro.stock.numero == 0) {
            libro.stock.tipo = TipoStock.AGOTADO
        }
        libroRepository.save(libro)
    }

    private companion object {
        const val PAGADO = "paid"
    }
}
