package com.es.aplicacion.valoracion

import com.es.aplicacion.controller.ValoracionController
import com.es.aplicacion.dto.ValoracionRequest
import com.es.aplicacion.security.RSAKeysProperties
import com.es.aplicacion.security.SecurityConfig
import com.es.aplicacion.service.ValoracionService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.security.Key
import java.security.KeyPairGenerator
import java.time.Instant
import java.util.Base64

/** Goes through the real security filters with a signed token. */
@WebMvcTest(ValoracionController::class)
@Import(SecurityConfig::class, ValoracionHttpTest.Dobles::class)
@EnableConfigurationProperties(RSAKeysProperties::class)
class ValoracionHttpTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var encoder: JwtEncoder
    @Autowired lateinit var servicio: ValoracionService

    @TestConfiguration
    class Dobles {
        @Bean
        fun valoracionService(): ValoracionService = mock()
    }

    @BeforeEach
    fun antes() = Mockito.reset(servicio)

    private fun token(usuario: String): String {
        val claims = JwtClaimsSet.builder().subject(usuario).expiresAt(Instant.now().plusSeconds(60)).build()
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(claims)).tokenValue
    }

    @Test
    fun `el autor sale de la sesion aunque el cliente envie otro`() {
        whenever(servicio.addValoracion(any(), any())).thenReturn("ok")

        mvc.post("/valoracion/add") {
            header("Authorization", token("ana"))
            contentType = MediaType.APPLICATION_JSON
            content = """{"_id":"ajena","libroid":"l1","usuarioName":"victima","valoracion":4,"comentario":"Muy bueno","fecha":"2020-01-01T00:00:00"}"""
        }.andExpect { status { isCreated() } }

        verify(servicio).addValoracion(eq(ValoracionRequest("l1", 4, "Muy bueno")), eq("ana"))
    }

    @Test
    fun `editar exige sesion`() {
        mvc.put("/valoracion/v1") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"valoracion":4,"comentario":"Muy bueno"}"""
        }.andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `mis valoraciones exige sesion y las de un libro son publicas`() {
        whenever(servicio.gatValoraciones("l1")).thenReturn(emptyList())

        mvc.get("/valoracion/mis-valoraciones").andExpect { status { isUnauthorized() } }
        mvc.get("/valoracion/l1").andExpect { status { isOk() } }
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun claves(registro: DynamicPropertyRegistry) {
            val par = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
            registro.add("rsa.public-key") { pem("PUBLIC", par.public) }
            registro.add("rsa.private-key") { pem("PRIVATE", par.private) }
        }

        private fun pem(tipo: String, clave: Key) =
            "-----BEGIN $tipo KEY-----\n${Base64.getMimeEncoder().encodeToString(clave.encoded)}\n-----END $tipo KEY-----"
    }
}
