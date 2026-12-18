# Gestor de Pedidos con Cola de Despacho Prioritaria (`pedidos_y_colas_de_despacho`)

API REST construida con **Java 21**, **Spring Boot**, **Spring Data JPA** y **PostgreSQL** para gestionar el ciclo de vida de pedidos, su despacho prioritario en memoria y el registro reciente de eventos.

Este proyecto forma parte de una serie de laboratorios backend progresivos orientada a llevar una aplicación desde **dominio puro en Java** hasta **persistencia relacional optimizada, pruebas automatizadas, contenedores Docker y despliegue en AWS (EC2 + RDS)**.

---

## La idea y el porqué del diseño

Más allá de un CRUD básico, el proyecto resuelve problemas reales que aparecen en sistemas de pedidos y entrevistas técnicas backend:

1. **Dominio encapsulado y máquina de estados estricta:** las entidades `Pedido` y `DetallePedido` no exponen setters públicos. Cualquier cambio pasa por métodos de dominio (`agregarDetalle`, `avanzarEstado`, `cancelarPedido`) que protegen las reglas de negocio e impiden estados inconsistentes.
2. **Consolidación de productos y precio congelado:** si un pedido incluye el mismo producto repetido (ignorando mayúsculas y espacios), se consolidan sus cantidades en una sola línea. Si el mismo producto llega con precios distintos, se rechaza (`400 Bad Request`). El precio unitario se guarda en `DetallePedido` para congelar el valor histórico.
3. **Prioridad de despacho en RAM (`PriorityQueue`):** los pedidos `PENDIENTE` se ordenan colocando `URGENTE` antes que `NORMAL` y desempatando por `fechaCreacion` (FIFO). Al reiniciar la aplicación, `@PostConstruct` recarga la cola desde PostgreSQL.
   * *Trade-off arquitectónico:* en producción con múltiples réplicas del backend, una cola en memoria se desincronizaría entre instancias y se reemplazaría por consultas ordenadas en base de datos o un broker externo (RabbitMQ / SQS). Aquí se mantiene en RAM como ejercicio controlado de estructuras de datos.
4. **Bitácora acotada (`ArrayDeque`):** almacena únicamente los últimos **10 eventos** de cambio de estado (el más reciente en el índice `0`) y se devuelve como copia inmutable (`List.copyOf`) para evitar mutaciones externas.
5. **Control del problema N+1 y `FetchType.LAZY`:**
   * `@ManyToOne` está configurado explícitamente en `FetchType.LAZY` (no `EAGER` por defecto).
   * Para consultar un pedido con sus detalles o cargar pedidos `PENDIENTE`, el repositorio usa `LEFT JOIN FETCH` (1 sola consulta SQL en lugar de `1 + N`).
   * Para listados paginados (`Page<T>` / `Pageable`), se proyecta directamente a `PedidoResumenResponse` **sin tocar la colección `detalles`**, evitando traer toda la tabla a memoria RAM y manteniendo el `LIMIT / OFFSET` real en PostgreSQL.
   * `spring.jpa.open-in-view=false` desactiva *Open Session In View* para evitar conexiones retenidas y garantizar que los datos necesarios se carguen dentro de `@Transactional`.
6. **Contratos REST explícitos con DTOs (`record`):** nunca se exponen entidades JPA directamente al exterior. Se usan `record` inmutables para evitar bucles infinitos de serialización y controlar exactamente qué entra y qué sale.
7. **Seguridad y portabilidad en la nube:** las credenciales nunca se suben al repositorio (se gestionan por variables de entorno / perfiles locales ignorados en `.gitignore`). En AWS, la base PostgreSQL (RDS) queda aislada sin acceso público y únicamente accesible desde el Security Group de la instancia EC2.

---

## Stack tecnológico

* **Lenguaje:** Java 21
* **Framework:** Spring Boot (Web, Data JPA, Validation)
* **Base de datos:** PostgreSQL 16
* **Utilidades:** Lombok
* **Testing:** JUnit 5, Mockito, MockMvc y colección automatizada de Postman
* **Contenedores:** Docker (multi-etapa) y Docker Compose
* **Cloud:** Amazon EC2 + Amazon RDS (PostgreSQL)

---

## Reglas de negocio

### Máquina de estados

```text
PENDIENTE ──► EN_PREPARACION ──► LISTO ──► ENTREGADO
    │               │
    └───────────────┴──────────► CANCELADO
