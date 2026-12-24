package com.es.aplicacion.compra

import com.es.aplicacion.dto.LibroDTO
import com.es.aplicacion.error.exception.BadRequest
import com.es.aplicacion.error.exception.NotFound
import com.es.aplicacion.model.*
import com.es.aplicacion.repository.CompraRepository
import com.es.aplicacion.repository.LibroRepository
import com.es.aplicacion.repository.PedidoRepository
import com.es.aplicacion.repository.UsuarioRepository
import com.es.aplicacion.service.CompraService
import com.es.aplicacion.service.PaymentService
import com.es.aplicacion.service.buildSession
import com.es.aplicacion.service.itemsConEnvio
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.stripe.model.checkout.Session
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.*
import org.springframework.dao.DuplicateKeyException
import java.util.*

class PagoTest {
    private val compraRepository: CompraRepository = mock()
    private val usuarioRepository: UsuarioRepository = mock()
    private val libroRepository: LibroRepository = mock()
    private val pedidoRepository: PedidoRepository = mock()
    private val paymentService: PaymentService = mock()
    private val service =
        CompraService(compraRepository, usuarioRepository, libroRepository, pedidoRepository, paymentService)

    private val direccion: Direccion = mock()
    private val libro = Libro(_id = "libro1", titulo = "El Quijote", precio = 19.99, stock = Stock(TipoStock.DISPONIBLE, 5))

    @BeforeEach
    fun setUp() {
        whenever(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(mock()))
        whenever(libroRepository.findById("libro1")).thenReturn(Optional.of(libro))
        val session = Session().apply { id = "cs_1"; url = "https://stripe.test/cs_1" }
        whenever(paymentService.crearCheckoutSession(any())).thenReturn(session)
    }

    private fun compra(cantidad: Int = 2, precio: Double = 19.99, usuario: String = "ana") =
        Compra(usuario, listOf(ItemCompra(LibroDTO("libro1", "El Quijote", precio, "EUR"), cantidad)), "2020-01-01", direccion)

    private fun pedidoGuardado(estadoStripe: String, cantidad: Int = 2, estado: EstadoPedido = EstadoPedido.PENDIENTE) {
        whenever(pedidoRepository.findByUsuarioName("ana"))
            .thenReturn(listOf(Pedido("cs_1", "ana", compra(cantidad), estado)))
        whenever(paymentService.obtenerEstadoPago("cs_1")).thenReturn(estadoStripe)
    }

    // --- Price

    @Test
    fun `los centimos no se pierden al enviar el precio a Stripe`() {
        val lineItem = buildSession(LibroDTO("libro1", "El Quijote", 19.99, "EUR"), 1)

        assertEquals(1999L, lineItem.priceData.unitAmount)
    }

    @Test
    fun `el checkout cobra el precio de la base de datos y no el del cliente`() {
        service.crearCheckout(compra(precio = 0.01), "ana")

        val cobrada = argumentCaptor<Compra>()
        verify(paymentService).crearCheckoutSession(cobrada.capture())
        assertEquals(19.99, cobrada.firstValue.items.single().libro.precio)
    }

    @Test
    fun `el checkout rechaza cantidades negativas`() {
        assertThrows<BadRequest> { service.crearCheckout(compra(cantidad = -1), "ana") }
        verify(paymentService, never()).crearCheckoutSession(any())
    }

    @Test
    fun `el checkout rechaza una compra vacia`() {
        assertThrows<BadRequest> { service.crearCheckout(Compra("ana", emptyList(), "", direccion), "ana") }
    }

    @Test
    fun `el checkout suma las lineas repetidas al comprobar el stock`() {
        val item = compra(cantidad = 3).items.single()
        val repetida = Compra("ana", listOf(item, item), "", direccion)

        assertThrows<BadRequest> { service.crearCheckout(repetida, "ana") }
    }

    @Test
    fun `el checkout rechaza un libro que no existe`() {
        whenever(libroRepository.findById("libro1")).thenReturn(Optional.empty())

        assertThrows<NotFound> { service.crearCheckout(compra(), "ana") }
    }

    @Test
    fun `el checkout rechaza a un usuario que no existe`() {
        whenever(usuarioRepository.findByUsername("nadie")).thenReturn(Optional.empty())

        assertThrows<BadRequest> { service.crearCheckout(compra(), "nadie") }
    }

    @Test
    fun `el envio se cobra hasta 50 euros sin guardarse en la compra`() {
        val barata = compra(precio = 25.0)
        val cara = compra(precio = 25.01)

        assertEquals("Envio", itemsConEnvio(barata).last().libro.titulo)
        assertEquals(1, barata.items.size)
        assertEquals(1, itemsConEnvio(cara).size)
    }

    // --- Owner

    @Test
    fun `el pedido se guarda a nombre del usuario autenticado`() {
        service.crearCheckout(compra(usuario = "otro"), "ana")

        val pedido = argumentCaptor<Pedido>()
        verify(pedidoRepository).save(pedido.capture())
        assertEquals("ana", pedido.firstValue.usuarioName)
        assertEquals("ana", pedido.firstValue.compra.usuarioName)
        assertEquals("cs_1", pedido.firstValue.sessionId)
    }

    @Test
    fun `no se puede consultar el pago de otro usuario`() {
        whenever(pedidoRepository.findById("cs_1")).thenReturn(Optional.of(Pedido("cs_1", "otro", compra())))
        whenever(paymentService.obtenerEstadoPago("cs_1")).thenReturn("paid")

        assertThrows<NotFound> { service.obtenerEstadoPago("cs_1", "ana") }
    }

    // --- Confirmation

    @Test
    fun `sin pago confirmado no se registra la compra ni baja el stock`() {
        pedidoGuardado(estadoStripe = "unpaid")

        assertThrows<BadRequest> { service.confirmarPago("ana") }
        verify(compraRepository, never()).insert(any<Compra>())
        assertEquals(5, libro.stock.numero)
    }

    @Test
    fun `sin ningun pedido no se puede confirmar`() {
        whenever(pedidoRepository.findByUsuarioName("ana")).thenReturn(emptyList())

        assertThrows<BadRequest> { service.confirmarPago("ana") }
    }

    @Test
    fun `un pago confirmado registra la compra con el id de Stripe y baja el stock`() {
        pedidoGuardado(estadoStripe = "paid")

        service.confirmarPago("ana")

        val registrada = argumentCaptor<Compra>()
        verify(compraRepository).insert(registrada.capture())
        assertEquals("cs_1", registrada.firstValue.id)
        assertEquals(3, libro.stock.numero)
    }

    @Test
    fun `confirmar un pedido ya completado no repite nada`() {
        pedidoGuardado(estadoStripe = "paid", estado = EstadoPedido.COMPLETADO)

        service.confirmarPago("ana")

        verify(compraRepository, never()).insert(any<Compra>())
        assertEquals(5, libro.stock.numero)
    }

    @Test
    fun `una compra antigua no da por pagada la nueva`() {
        val antigua = Pedido("cs_0", "ana", compra().copy(fechaCompra = "2026-01-01T10:00"), EstadoPedido.COMPLETADO)
        val nueva = Pedido("cs_1", "ana", compra().copy(fechaCompra = "2026-02-01T10:00"))
        whenever(pedidoRepository.findByUsuarioName("ana")).thenReturn(listOf(antigua, nueva))
        whenever(paymentService.obtenerEstadoPago("cs_1")).thenReturn("unpaid")

        assertThrows<BadRequest> { service.confirmarPago("ana") }
    }

    @Test
    fun `dos confirmaciones a la vez solo bajan el stock una vez`() {
        pedidoGuardado(estadoStripe = "paid")
        whenever(compraRepository.insert(any<Compra>())).thenThrow(DuplicateKeyException("cs_1"))

        service.confirmarPago("ana")

        assertEquals(5, libro.stock.numero)
    }

    @Test
    fun `una compra pagada se registra aunque ya no quede stock`() {
        libro.stock.numero = 1
        pedidoGuardado(estadoStripe = "paid")

        service.confirmarPago("ana")

        verify(compraRepository).insert(any<Compra>())
        assertEquals(0, libro.stock.numero)
        assertEquals(TipoStock.AGOTADO, libro.stock.tipo)
    }

    // --- Contract with the app

    @Test
    fun `el id interno no cambia el JSON que recibe la app`() {
        val json = jacksonObjectMapper().valueToTree<JsonNode>(
            Compra("ana", emptyList(), "2026", direccionReal()).apply { id = "cs_1" }
        )

        assertFalse(json.has("id"))
    }

    private fun direccionReal(): Direccion =
        jacksonObjectMapper().readValue(
            """{"calle":"Mayor","num":"1","municipio":"Cadiz","provincia":"Cadiz"}""", Direccion::class.java
        )
}
