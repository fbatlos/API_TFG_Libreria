# LeafRead API

[![CI](https://github.com/fbatlos/API_TFG_Libreria/actions/workflows/ci.yml/badge.svg)](https://github.com/fbatlos/API_TFG_Libreria/actions/workflows/ci.yml)

API REST de una librería online, hecha con **Kotlin y Spring Boot**. Gestiona usuarios, catálogo, carrito, compras con pago por Stripe, valoraciones y tickets de soporte. Es el backend de la app [KotlinLibreriaKMP](https://github.com/fbatlos/KotlinLibreriaKMP) (Android y escritorio).

Proyecto final de ciclo (TFG) de Francisco José Batista de los Santos.

![Swagger UI](src/main/resources/imagenes/demostracionSwagger.png)

**Documentación de la API:** [consúltala aquí](https://fbatlos.github.io/Portafolio-Web/leafread-api/), sin esperas. Es una copia fija del contrato OpenAPI, solo de lectura. La versión desplegada está en [Render](https://api-tfg-libreria.onrender.com/swagger-ui/index.html), en un plan gratuito que puede tardar más de un minuto en despertar.

## Qué hace

- **Usuarios:** registro y login con JWT, direcciones, favoritos, cesta y avatar. Roles `USER` y `ADMIN`.
- **Libros:** listado público con filtros, búsqueda por texto y CRUD solo para administradores. Control de stock.
- **Compras:** sesión de pago con Stripe, comprobación del estado, tickets de compra y descuento automático de stock.
- **Valoraciones:** nota de 1 a 5 con comentario, que el autor puede editar. Solo puede valorar quien compró el libro, y una vez por libro. El autor sale siempre de la sesión. [Diseño](docs/resenas.md).
- **Soporte:** tickets de duda entre usuario y administrador.

## Stack

| Capa | Tecnología |
|---|---|
| Lenguaje | Kotlin 1.9, Java 17 |
| Framework | Spring Boot 3.4 |
| Base de datos | MongoDB |
| Seguridad | Spring Security, OAuth2 Resource Server, JWT firmado con RSA |
| Pagos | Stripe |
| Documentación | springdoc OpenAPI y Swagger UI |
| Pruebas | JUnit 5 y Mockito (78 tests) |
| Despliegue | Docker y Render |

## Arquitectura

Capas clásicas, con una carpeta por responsabilidad en `src/main/kotlin/com/es/aplicacion`:

```
controller   Endpoints REST
service      Reglas de negocio y validaciones
repository   Acceso a MongoDB
model        Documentos (Usuario, Libro, Compra, Valoracion, Ticket...)
dto          Objetos de entrada y salida
security     Configuración de Spring Security y claves RSA
error        Excepciones propias y manejador global de errores
config       OpenAPI y Stripe
```

## Endpoints

| Método | Ruta | Descripción | Acceso |
|---|---|---|---|
| POST | `/usuarios/register` | Registro | Público |
| POST | `/usuarios/login` | Login, devuelve el token JWT | Público |
| GET | `/usuarios/usuario` | Datos del usuario autenticado | Usuario |
| PUT, DELETE | `/usuarios/direccion` | Gestión de direcciones | Usuario |
| GET, POST, DELETE | `/usuarios/favoritos` | Libros favoritos | Usuario |
| GET, POST, PUT, DELETE | `/usuarios/cesta` | Cesta de la compra | Usuario |
| PUT | `/usuarios/avatar` | Cambiar avatar | Usuario |
| GET | `/libros` | Listar libros con filtros | Público |
| GET | `/libros/buscar` | Búsqueda por texto | Usuario |
| POST | `/libros/admin/libro` | Crear libro | Admin |
| PUT, DELETE | `/libros/admin/libros/{id}` | Editar y borrar libro | Admin |
| POST | `/compra/checkout` | Crear sesión de pago | Usuario |
| GET | `/compra/estado/{sessionId}` | Estado del pago | Usuario |
| POST | `/compra/ticket` | Confirmar el pago y registrar la compra | Usuario |
| GET | `/compra/tickets` | Tickets del usuario | Usuario |
| GET | `/compra/admin/tickets` | Todos los tickets | Admin |
| POST | `/compra/actualizar-stock` | Igual que `/compra/ticket`; se mantiene por compatibilidad con la app | Usuario |
| GET | `/valoracion/{libro_id}` | Valoraciones de un libro | Público |
| POST | `/valoracion/add` | Valorar un libro comprado | Usuario |
| GET | `/valoracion/mis-valoraciones` | Mis valoraciones | Usuario |
| PUT | `/valoracion/{id}` | Editar mi valoración | Usuario |
| DELETE | `/valoracion/eliminar/{id}` | Borrar valoración | Usuario |
| GET | `/avatar/allAvatares` | Listar avatares | Usuario |
| GET | `/avatar/miAvatar/{id}` | Obtener avatar | Usuario |
| POST | `/ticket/enviar` | Enviar ticket de duda | Usuario |
| GET | `/ticket/admin/tickets` | Ver tickets de duda | Admin |
| DELETE | `/ticket/admin/ticket/{id}` | Borrar ticket de duda | Admin |

Los errores devuelven un JSON uniforme con los códigos `400`, `401`, `403`, `404` y `409` según el caso.

## Cómo se protege el pago

- El cliente solo elige libros, cantidades y dirección. El precio sale de la base de datos y el comprador, del token.
- Al crear el checkout se guarda un pedido pendiente con el identificador de la sesión de Stripe.
- La compra se registra y el stock baja solo si Stripe responde `paid`.
- Ese identificador es la clave única de la compra: repetir la confirmación no la duplica.

## Administradores

El registro público crea siempre usuarios normales. Para dar permisos de administrador, cambia el campo `roles` del usuario a `ADMIN` en la base de datos.

## Cómo ejecutarlo

Requisitos: JDK 17, una instancia de MongoDB y una clave de prueba de Stripe.

**1. Claves RSA para firmar los JWT.** Desde `src/main/resources/certs`:

```bash
openssl genrsa -out keypair.pem 2048
openssl rsa -in keypair.pem -pubout -out public.pem
openssl pkcs8 -topk8 -inform PEM -outform PEM -nocrypt -in keypair.pem -out private.pem
```

**2. Variables de entorno.** Copia `.env.example` a `src/main/resources/.env.properties` y rellena tus valores. Ese archivo y los `.pem` están en `.gitignore`.

**3. Arranque.**

```bash
./gradlew bootRun
```

La API queda en `http://localhost:8080` y Swagger en `/swagger-ui/index.html`.

**Docker.** `docker build -f dockerfile -t leafread-api .` compila el proyecto y crea la imagen, sin claves dentro.

**Despliegue.** `render.yaml` define el servicio en Render. Necesita las variables `MONGO_URI`, `KEYSECRETA` (clave de Stripe), `RSA_PRIVATE_KEY` y `RSA_PUBLIC_KEY` (en formato PEM).

## Pruebas

```bash
./gradlew test
```

78 pruebas sobre los servicios de usuarios, libros, compras, valoraciones y avatares. Las de valoraciones pasan también por los filtros de seguridad, con un token firmado. GitHub Actions compila el proyecto y las ejecuta en cada PR y en cada push a `main`.

![Tests de usuario](src/main/resources/imagenes/testUsuario.png)
![Tests de compra](src/main/resources/imagenes/testCompra.png)

## Mejoras previstas

- Pruebas de integración de los controladores, en especial de las reglas de acceso por rol.
- Webhook de Stripe, para confirmar el pago aunque el usuario no vuelva a la app.
- Medición de cobertura.
- Perfiles de configuración por entorno.
- Paginación en el listado de libros.

## Autor

**Francisco José Batista de los Santos**: desarrollador backend y full-stack junior.
GitHub: [@fbatlos](https://github.com/fbatlos)
