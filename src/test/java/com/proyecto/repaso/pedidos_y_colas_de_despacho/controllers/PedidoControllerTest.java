package com.proyecto.repaso.pedidos_y_colas_de_despacho.controllers;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.exceptions.GlobalExceptionHandler;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.DetallePedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.Pedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.PrioridadPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.repositories.PedidoRepository;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.services.PedidoServiceImple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.data.web.SortHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PedidoControllerTest {

    private static final String JSON_PEDIDO_VALIDO = """
            {
              "nombreCliente": "  Ana  ",
              "prioridad": "URGENTE",
              "detalles": [
                {"nombreProducto": " Cafe ", "cantidad": 2, "precioUnitario": 5.00},
                {"nombreProducto": "cafe", "cantidad": 1, "precioUnitario": 5.00}
              ]
            }
            """;

    private static final String JSON_PEDIDO_MISMO_PRODUCTO_DISTINTO_PRECIO = """
            {
              "nombreCliente": "Ana",
              "prioridad": "NORMAL",
              "detalles": [
                {"nombreProducto": "Cafe", "cantidad": 1, "precioUnitario": 10.00},
                {"nombreProducto": " CAFE ", "cantidad": 2, "precioUnitario": 12.00}
              ]
            }
            """;

    @Mock
    private PedidoRepository repo;

    private PedidoServiceImple service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = new PedidoServiceImple(repo);
        PageableHandlerMethodArgumentResolver pageableResolver =
                new PageableHandlerMethodArgumentResolver(new SortHandlerMethodArgumentResolver());
        mockMvc = MockMvcBuilders.standaloneSetup(new PedidoController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(pageableResolver)
                .build();
    }

    // ---------------------------------------------------------------- POST /api/v1/pedidos

    @Test
    @DisplayName("POST /api/v1/pedidos: crea el pedido consolidado y responde 201 Created")
    void crearPedidoValidoDevuelve201() throws Exception {
        when(repo.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            ReflectionTestUtils.setField(pedido, "id", 1L);
            return pedido;
        });

        mockMvc.perform(post("/api/v1/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_PEDIDO_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nombreCliente").value("Ana"))
                .andExpect(jsonPath("$.prioridad").value("URGENTE"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(jsonPath("$.detalles.length()").value(1))
                .andExpect(jsonPath("$.detalles[0].nombreProducto").value("Cafe"))
                .andExpect(jsonPath("$.detalles[0].cantidad").value(3));

        verify(repo).save(any(Pedido.class));
    }

    @Test
    @DisplayName("POST /api/v1/pedidos: mismo producto con distinto precio responde 400 Bad Request (no 500)")
    void crearPedidoMismoProductoDistintoPrecioDevuelve400() throws Exception {
        mockMvc.perform(post("/api/v1/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_PEDIDO_MISMO_PRODUCTO_DISTINTO_PRECIO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.mensaje").value(containsString("precios")))
                .andExpect(jsonPath("$.timestamp").exists());

        verify(repo, never()).save(any(Pedido.class));
        verifyNoInteractions(repo);
    }

    @Test
    @DisplayName("POST /api/v1/pedidos: datos inválidos de validación responden 400 Bad Request")
    void crearPedidoConDatosInvalidosDevuelve400() throws Exception {
        String json = """
                {
                  "nombreCliente": "   ",
                  "prioridad": "NORMAL",
                  "detalles": []
                }
                """;

        mockMvc.perform(post("/api/v1/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(repo);
    }

    // ---------------------------------------------------------------- GET /api/v1/pedidos

    @Test
    @DisplayName("GET /api/v1/pedidos: lista paginada por estado con sort responde 200 OK (no 405)")
    void listarPorEstadoConPaginacionYSortDevuelve200() throws Exception {
        Pedido p1 = pedidoConId(10L, "Ana", PrioridadPedido.URGENTE, EstadoPedido.PENDIENTE);
        p1.agregarDetalle(new DetallePedido("Cafe", 2, new BigDecimal("4.50")));
        Pedido p2 = pedidoConId(11L, "Beto", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        p2.agregarDetalle(new DetallePedido("Te", 1, new BigDecimal("2.00")));
        when(repo.findByEstado(eq(EstadoPedido.PENDIENTE), any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(p1, p2), invocation.getArgument(1), 5));

        mockMvc.perform(get("/api/v1/pedidos")
                        .param("estado", "PENDIENTE")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "fechaCreacion,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(10))
                .andExpect(jsonPath("$.content[0].nombreCliente").value("Ana"))
                .andExpect(jsonPath("$.content[0].prioridad").value("URGENTE"))
                .andExpect(jsonPath("$.content[0].estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.content[1].id").value(11))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(2));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repo).findByEstado(eq(EstadoPedido.PENDIENTE), captor.capture());
        Pageable pageableUsado = captor.getValue();
        assertThat(pageableUsado.getPageNumber()).isZero();
        assertThat(pageableUsado.getPageSize()).isEqualTo(2);
        Sort.Order orden = pageableUsado.getSort().getOrderFor("fechaCreacion");
        assertThat(orden).isNotNull();
        assertThat(orden.getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    @DisplayName("GET /api/v1/pedidos: estado INVENTADO responde 400 Bad Request (no 405)")
    void listarPorEstadoInventadoDevuelve400() throws Exception {
        mockMvc.perform(get("/api/v1/pedidos")
                        .param("estado", "INVENTADO")
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.mensaje").value(containsString("estado")))
                .andExpect(jsonPath("$.timestamp").exists());

        verifyNoInteractions(repo);
    }

    @Test
    @DisplayName("GET /api/v1/pedidos: sin parámetro estado responde 400 Bad Request")
    void listarPorEstadoSinParametroDevuelve400() throws Exception {
        mockMvc.perform(get("/api/v1/pedidos"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(repo);
    }

    // ---------------------------------------------------------------- GET /api/v1/pedidos/{id}

    @Test
    @DisplayName("GET /api/v1/pedidos/{id}: devuelve el pedido con sus detalles")
    void obtenerPorIdExistenteDevuelve200() throws Exception {
        Pedido pedido = pedidoConId(7L, "Luis", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        pedido.agregarDetalle(new DetallePedido("Mouse", 2, new BigDecimal("8.50")));
        when(repo.findByIdConDetalles(7L)).thenReturn(Optional.of(pedido));

        mockMvc.perform(get("/api/v1/pedidos/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.nombreCliente").value("Luis"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.detalles.length()").value(1))
                .andExpect(jsonPath("$.detalles[0].nombreProducto").value("Mouse"))
                .andExpect(jsonPath("$.detalles[0].cantidad").value(2));

        verify(repo).findByIdConDetalles(7L);
    }

    @Test
    @DisplayName("GET /api/v1/pedidos/{id}: pedido inexistente responde 404 Not Found")
    void obtenerPorIdInexistenteDevuelve404() throws Exception {
        when(repo.findByIdConDetalles(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/pedidos/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.mensaje").value(containsString("99")));
    }

    @Test
    @DisplayName("GET /api/v1/pedidos/{id}: id no numérico responde 400 Bad Request")
    void obtenerPorIdConIdNoNumericoDevuelve400() throws Exception {
        mockMvc.perform(get("/api/v1/pedidos/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.mensaje").value(containsString("id")));

        verifyNoInteractions(repo);
    }

    // ---------------------------------------------------------------- cola de despacho

    @Test
    @DisplayName("GET /api/v1/pedidos/cola/siguiente: cola vacía responde 404 Not Found")
    void siguienteEnColaVaciaDevuelve404() throws Exception {
        mockMvc.perform(get("/api/v1/pedidos/cola/siguiente"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(repo);
    }

    @Test
    @DisplayName("POST /api/v1/pedidos/cola/despachar: cola vacía responde 404 Not Found")
    void despacharColaVaciaDevuelve404() throws Exception {
        mockMvc.perform(post("/api/v1/pedidos/cola/despachar"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(repo);
    }

    @Test
    @DisplayName("GET /api/v1/pedidos/cola/siguiente: devuelve el pedido de la cola con 200 OK")
    void siguienteEnColaDevuelve200() throws Exception {
        when(repo.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            ReflectionTestUtils.setField(pedido, "id", 1L);
            return pedido;
        });
        mockMvc.perform(post("/api/v1/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_PEDIDO_VALIDO))
                .andExpect(status().isCreated());

        Pedido almacenado = pedidoConId(1L, "Ana", PrioridadPedido.URGENTE, EstadoPedido.PENDIENTE);
        almacenado.agregarDetalle(new DetallePedido("Cafe", 3, new BigDecimal("5.00")));
        when(repo.findByIdConDetalles(1L)).thenReturn(Optional.of(almacenado));

        mockMvc.perform(get("/api/v1/pedidos/cola/siguiente"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.detalles[0].cantidad").value(3));

        verify(repo).findByIdConDetalles(1L);
    }

    @Test
    @DisplayName("POST /api/v1/pedidos/cola/despachar: despacha el pedido a EN_PREPARACION y registra bitácora")
    void despacharSiguienteDevuelve200() throws Exception {
        when(repo.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            if (pedido.getId() == null) {
                ReflectionTestUtils.setField(pedido, "id", 1L);
            }
            return pedido;
        });
        mockMvc.perform(post("/api/v1/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_PEDIDO_VALIDO))
                .andExpect(status().isCreated());

        Pedido almacenado = pedidoConId(1L, "Ana", PrioridadPedido.URGENTE, EstadoPedido.PENDIENTE);
        almacenado.agregarDetalle(new DetallePedido("Cafe", 3, new BigDecimal("5.00")));
        when(repo.findByIdConDetalles(1L)).thenReturn(Optional.of(almacenado));

        mockMvc.perform(post("/api/v1/pedidos/cola/despachar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"));

        mockMvc.perform(get("/api/v1/pedidos/bitacora"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].pedidoId").value(1))
                .andExpect(jsonPath("$[0].estadoAnterior").value("PENDIENTE"))
                .andExpect(jsonPath("$[0].estadoNuevo").value("EN_PREPARACION"))
                .andExpect(jsonPath("$[1].estadoAnterior").doesNotExist())
                .andExpect(jsonPath("$[1].estadoNuevo").value("PENDIENTE"));
    }

    // ---------------------------------------------------------------- PATCH avanzar / cancelar

    @Test
    @DisplayName("PATCH /api/v1/pedidos/{id}/avanzar: avanza el estado y responde 200 OK")
    void avanzarEstadoDevuelve200() throws Exception {
        Pedido pedido = pedidoConId(2L, "Beto", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        when(repo.findByIdConDetalles(2L)).thenReturn(Optional.of(pedido));
        when(repo.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(patch("/api/v1/pedidos/2/avanzar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"));

        verify(repo).save(pedido);
    }

    @Test
    @DisplayName("PATCH /api/v1/pedidos/{id}/cancelar: cancela desde PENDIENTE y responde 200 OK")
    void cancelarPedidoDevuelve200() throws Exception {
        Pedido pedido = pedidoConId(3L, "Carla", PrioridadPedido.URGENTE, EstadoPedido.PENDIENTE);
        when(repo.findByIdConDetalles(3L)).thenReturn(Optional.of(pedido));
        when(repo.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(patch("/api/v1/pedidos/3/cancelar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.estado").value("CANCELADO"));

        verify(repo).save(pedido);
    }

    @Test
    @DisplayName("PATCH /api/v1/pedidos/{id}/cancelar: transición inválida responde 409 Conflict")
    void cancelarPedidoEnEstadoInvalidoDevuelve409() throws Exception {
        Pedido pedido = pedidoConId(4L, "Diana", PrioridadPedido.NORMAL, EstadoPedido.LISTO);
        when(repo.findByIdConDetalles(4L)).thenReturn(Optional.of(pedido));

        mockMvc.perform(patch("/api/v1/pedidos/4/cancelar"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.mensaje").value(containsString("LISTO")));

        verify(repo, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("PATCH /api/v1/pedidos/{id}/avanzar: pedido inexistente responde 404 Not Found")
    void avanzarPedidoInexistenteDevuelve404() throws Exception {
        when(repo.findByIdConDetalles(50L)).thenReturn(Optional.empty());

        mockMvc.perform(patch("/api/v1/pedidos/50/avanzar"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensaje").value(containsString("no existe")));

        verify(repo, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("GET /api/v1/pedidos/bitacora: devuelve la lista de eventos registrados")
    void obtenerBitacoraDevuelveLista() throws Exception {
        when(repo.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            ReflectionTestUtils.setField(pedido, "id", 8L);
            return pedido;
        });
        mockMvc.perform(post("/api/v1/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_PEDIDO_VALIDO))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/pedidos/bitacora"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].pedidoId").value(8))
                .andExpect(jsonPath("$[0].clienteNombre").value("Ana"))
                .andExpect(jsonPath("$[0].estadoAnterior").doesNotExist())
                .andExpect(jsonPath("$[0].estadoNuevo").value("PENDIENTE"));
    }

    // ---------------------------------------------------------------- helpers

    private static Pedido pedidoConId(long id, String cliente, PrioridadPedido prioridad, EstadoPedido estado) {
        Pedido pedido = new Pedido(cliente, prioridad);
        ReflectionTestUtils.setField(pedido, "id", id);
        switch (estado) {
            case PENDIENTE -> {
            }
            case EN_PREPARACION -> pedido.avanzarEstado();
            case LISTO -> {
                pedido.avanzarEstado();
                pedido.avanzarEstado();
            }
            case ENTREGADO -> {
                pedido.avanzarEstado();
                pedido.avanzarEstado();
                pedido.avanzarEstado();
            }
            case CANCELADO -> pedido.cancelarPedido();
        }
        return pedido;
    }
}
