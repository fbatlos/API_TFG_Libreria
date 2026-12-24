package com.es.aplicacion.service

import com.es.aplicacion.dto.LibroDTO
import com.es.aplicacion.model.Compra
import com.es.aplicacion.model.ItemCompra
import com.stripe.model.checkout.Session
import com.stripe.param.checkout.SessionCreateParams
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.math.RoundingMode

@Service
class PaymentService(
    @Value("\${stripe.success-url}")
    private val successUrl: String,
    @Value("\${stripe.cancel-url}")
    private val cancelUrl: String
) {

    fun crearCheckoutSession(compra: Compra): Session {
        val paramsBuilder = SessionCreateParams.builder()
            .setMode(SessionCreateParams.Mode.PAYMENT)
            .setSuccessUrl(successUrl)
            .setCancelUrl(cancelUrl)

        itemsConEnvio(compra).forEach { (libro, cantidad) -> paramsBuilder.addLineItem(buildSession(libro, cantidad)) }

        return Session.create(paramsBuilder.build())
    }

    fun obtenerEstadoPago(sesion: String): String {
        return Session.retrieve(sesion).paymentStatus
    }

}

/** Shipping is only charged in Stripe; it is not a book, so it is not added to the purchase. */
fun itemsConEnvio(compra: Compra): List<ItemCompra> {
    val total = compra.items.sumOf { it.libro.precio * it.cantidad }
    return if (total <= 50) compra.items + ItemCompra(LibroDTO(null, "Envio", 5.99, "eur"), 1) else compra.items
}

fun buildSession(libro: LibroDTO, cantidad: Int): SessionCreateParams.LineItem {
    val centimos = BigDecimal.valueOf(libro.precio).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()

    return SessionCreateParams.LineItem.builder()
        .setQuantity(cantidad.toLong())
        .setPriceData(
            SessionCreateParams.LineItem.PriceData.builder()
                .setCurrency("eur")
                .setUnitAmount(centimos)
                .setProductData(
                    SessionCreateParams.LineItem.PriceData.ProductData.builder()
                        .setName(libro.titulo)
                        .build()
                )
                .build()
        )
        .build()
}
