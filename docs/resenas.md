# Diseño de las reseñas

**Objetivo:** que las reseñas sean fiables (nadie publica en nombre de otro) y útiles para elegir un libro.

## Reglas
- El autor y la fecha los pone el servidor a partir de la sesión. Lo que envíe el cliente se ignora.
- Nota de 1 a 5. Comentario de 4 a 1.000 caracteres, sin contar espacios al principio y al final.
- Solo opina quien ha comprado el libro, y una vez por libro.
- El autor puede editar su reseña; queda marcada como editada y conserva la fecha original.
- La borra su autor o un administrador.
- La nota media se recalcula al publicar, editar y borrar.

## Decisiones
- **DTO de entrada propio** en vez de recibir el documento `Valoracion`: así el cliente no puede fijar el autor ni el `_id`. Los clientes antiguos siguen funcionando, porque los campos de más se ignoran.
- **La media se guarda en el libro** en vez de calcularse en cada consulta: el catálogo se lee mucho más de lo que se opina.
- **El resumen por estrellas lo calcula la app** con las reseñas que ya recibe. Con muchas reseñas por libro convendría paginar y calcularlo en la API.
- **Un administrador puede borrar, pero no editar**, para que nadie cambie las palabras de otra persona.
