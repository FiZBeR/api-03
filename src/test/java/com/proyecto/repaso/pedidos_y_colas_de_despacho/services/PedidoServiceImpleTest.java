package com.proyecto.repaso.pedidos_y_colas_de_despacho.services;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.CrearPedidoRequest;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.DetallePedidoRequest;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.EventoBitacoraResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.PedidoResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.PedidoResumenResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.exceptions.PedidoNoEncontradoException;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.exceptions.TransicionEstadoInvalidaException;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.DetallePedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.Pedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.PrioridadPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.repositories.PedidoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PedidoServiceImpleTest {

    @Mock
    private PedidoRepository repo;

    @InjectMocks
    private PedidoServiceImple service;

    @Test
    @DisplayName("Constructor: rechaza repositorio nulo")
    void constructorRechazaRepositorioNulo() {
        assertThatThrownBy(() -> new PedidoServiceImple(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repositorio");
    }

    // ---------------------------------------------------------------- crearPedido

    @Test
    @DisplayName("crearPedido: consolida detalles, usa la entidad devuelta por save, encola y registra bitácora")
    void crearPedidoValido() {
        Pedido guardado = pedidoConId(10L, "Ana", PrioridadPedido.URGENTE, EstadoPedido.PENDIENTE);
        guardado.agregarDetalle(new DetallePedido("Cafe", 3, new BigDecimal("5.00")));
        when(repo.save(any(Pedido.class))).thenReturn(guardado);

        CrearPedidoRequest request = new CrearPedidoRequest(
                "  Ana  ",
                PrioridadPedido.URGENTE,
                List.of(
                        new DetallePedidoRequest(" Cafe ", 2, new BigDecimal("5.00")),
                        new DetallePedidoRequest("cafe", 1, new BigDecimal("5.00"))
                ));

        PedidoResponse response = service.crearPedido(request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.nombreCliente()).isEqualTo("Ana");
        assertThat(response.prioridad()).isEqualTo(PrioridadPedido.URGENTE);
        assertThat(response.estado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(response.total()).isEqualByComparingTo("15.00");
        assertThat(response.detalles()).hasSize(1);
        assertThat(response.detalles().get(0).nombreProducto()).isEqualTo("Cafe");
        assertThat(response.detalles().get(0).cantidad()).isEqualTo(3);
        assertThat(response.detalles().get(0).subtotal()).isEqualByComparingTo("15.00");

        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getDetalles()).hasSize(1);
        assertThat(captor.getValue().getTotal()).isEqualByComparingTo("15.00");

        assertThat(colaDespacho()).containsExactly(guardado);
        assertThat(bitacora()).hasSize(1);
        EventoBitacoraResponse evento = bitacora().peekFirst();
        assertThat(evento.pedidoId()).isEqualTo(10L);
        assertThat(evento.estadoAnterior()).isNull();
        assertThat(evento.estadoNuevo()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(evento.clienteNombre()).isEqualTo("Ana");
        assertThat(evento.fechaHora()).isNotNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("solicitudesInvalidas")
    @DisplayName("crearPedido: rechaza solicitudes con datos inválidos sin guardar, encolar ni registrar bitácora")
    void crearPedidoRechazaDatosInvalidos(String caso, CrearPedidoRequest request) {
        assertThatThrownBy(() -> service.crearPedido(request))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repo, never()).save(any(Pedido.class));
        verifyNoInteractions(repo);
        assertThat(colaDespacho()).isEmpty();
        assertThat(bitacora()).isEmpty();
    }

    static Stream<Arguments> solicitudesInvalidas() {
        BigDecimal precio = new BigDecimal("10.00");
        DetallePedidoRequest detalleValido = new DetallePedidoRequest("Producto", 1, precio);
        return Stream.of(
                Arguments.of("request nula", null),
                Arguments.of("cliente nulo", new CrearPedidoRequest(null, PrioridadPedido.NORMAL, List.of(detalleValido))),
                Arguments.of("cliente en blanco", new CrearPedidoRequest("   ", PrioridadPedido.NORMAL, List.of(detalleValido))),
                Arguments.of("prioridad nula", new CrearPedidoRequest("Ana", null, List.of(detalleValido))),
                Arguments.of("detalles nulos", new CrearPedidoRequest("Ana", PrioridadPedido.NORMAL, null)),
                Arguments.of("detalles vacíos", new CrearPedidoRequest("Ana", PrioridadPedido.NORMAL, List.of())),
                Arguments.of("detalle nulo", new CrearPedidoRequest("Ana", PrioridadPedido.NORMAL,
                        Arrays.asList((DetallePedidoRequest) null))),
                Arguments.of("cantidad nula en detalle", new CrearPedidoRequest("Ana", PrioridadPedido.NORMAL,
                        Arrays.asList(new DetallePedidoRequest("Producto", null, precio)))),
                Arguments.of("producto en blanco", new CrearPedidoRequest("Ana", PrioridadPedido.NORMAL,
                        List.of(new DetallePedidoRequest("   ", 1, precio)))),
                Arguments.of("cantidad cero", new CrearPedidoRequest("Ana", PrioridadPedido.NORMAL,
                        List.of(new DetallePedidoRequest("Producto", 0, precio)))),
                Arguments.of("precio nulo", new CrearPedidoRequest("Ana", PrioridadPedido.NORMAL,
                        Arrays.asList(new DetallePedidoRequest("Producto", 1, null)))),
                Arguments.of("precio negativo", new CrearPedidoRequest("Ana", PrioridadPedido.NORMAL,
                        List.of(new DetallePedidoRequest("Producto", 1, new BigDecimal("-1.00")))))
        );
    }

    @Test
    @DisplayName("crearPedido: rechaza mismo producto con distinto precio unitario sin guardar")
    void crearPedidoRechazaMismoProductoConPrecioDistinto() {
        CrearPedidoRequest request = new CrearPedidoRequest(
                "Ana",
                PrioridadPedido.NORMAL,
                List.of(
                        new DetallePedidoRequest("Cafe", 1, new BigDecimal("10.00")),
                        new DetallePedidoRequest("  CAFE ", 2, new BigDecimal("12.00"))
                ));

        assertThatThrownBy(() -> service.crearPedido(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("precios");

        verify(repo, never()).save(any(Pedido.class));
        verifyNoInteractions(repo);
        assertThat(colaDespacho()).isEmpty();
        assertThat(bitacora()).isEmpty();
    }

    // ---------------------------------------------------------------- obtenerPorId

    @Test
    @DisplayName("obtenerPorId: devuelve el pedido con sus detalles usando findByIdConDetalles")
    void obtenerPorIdExistente() {
        Pedido pedido = pedidoConId(7L, "Luis", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        pedido.agregarDetalle(new DetallePedido("Mouse", 2, new BigDecimal("8.50")));
        when(repo.findByIdConDetalles(7L)).thenReturn(Optional.of(pedido));

        PedidoResponse response = service.obtenerPorId(7L);

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.nombreCliente()).isEqualTo("Luis");
        assertThat(response.prioridad()).isEqualTo(PrioridadPedido.NORMAL);
        assertThat(response.estado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(response.fechaCreacion()).isEqualTo(pedido.getFechaCreacion());
        assertThat(response.total()).isEqualByComparingTo("17.00");
        assertThat(response.detalles()).hasSize(1);
        assertThat(response.detalles().get(0).nombreProducto()).isEqualTo("Mouse");
        assertThat(response.detalles().get(0).cantidad()).isEqualTo(2);
        assertThat(response.detalles().get(0).precioUnitario()).isEqualByComparingTo("8.50");
        assertThat(response.detalles().get(0).subtotal()).isEqualByComparingTo("17.00");

        verify(repo).findByIdConDetalles(7L);
        verifyNoMoreInteractions(repo);
    }

    @Test
    @DisplayName("obtenerPorId: lanza PedidoNoEncontradoException cuando el pedido no existe")
    void obtenerPorIdInexistente() {
        when(repo.findByIdConDetalles(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtenerPorId(99L))
                .isInstanceOf(PedidoNoEncontradoException.class)
                .hasMessageContaining("99");
    }

    @ParameterizedTest
    @MethodSource("idsInvalidos")
    @DisplayName("obtenerPorId: rechaza id nulo o menor o igual a cero")
    void obtenerPorIdRechazaIdInvalido(Long id) {
        assertThatThrownBy(() -> service.obtenerPorId(id))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Id");

        verifyNoInteractions(repo);
    }

    static Stream<Long> idsInvalidos() {
        return Stream.of(null, 0L, -1L, -100L);
    }

    // ---------------------------------------------------------------- listarPorEstado

    @Test
    @DisplayName("listarPorEstado: pagina y mapea a PedidoResumenResponse conservando totalElements y totalPages")
    void listarPorEstadoMapeaPagina() {
        Pedido p1 = pedidoConId(1L, "Ana", PrioridadPedido.URGENTE, EstadoPedido.PENDIENTE);
        p1.agregarDetalle(new DetallePedido("Cafe", 2, new BigDecimal("4.50")));
        Pedido p2 = pedidoConId(2L, "Beto", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        p2.agregarDetalle(new DetallePedido("Te", 1, new BigDecimal("2.00")));
        Pageable pageable = PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "fechaCreacion"));
        Page<Pedido> pagina = new PageImpl<>(List.of(p1, p2), pageable, 5);
        when(repo.findByEstado(EstadoPedido.PENDIENTE, pageable)).thenReturn(pagina);

        Page<PedidoResumenResponse> resultado = service.listarPorEstado(EstadoPedido.PENDIENTE, pageable);

        assertThat(resultado.getTotalElements()).isEqualTo(5);
        assertThat(resultado.getTotalPages()).isEqualTo(3);
        assertThat(resultado.getNumber()).isEqualTo(0);
        assertThat(resultado.getSize()).isEqualTo(2);
        assertThat(resultado.getContent()).hasSize(2);

        PedidoResumenResponse r1 = resultado.getContent().get(0);
        assertThat(r1.id()).isEqualTo(1L);
        assertThat(r1.nombreCliente()).isEqualTo("Ana");
        assertThat(r1.prioridad()).isEqualTo(PrioridadPedido.URGENTE);
        assertThat(r1.estado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(r1.fechaCreacion()).isEqualTo(p1.getFechaCreacion());
        assertThat(r1.total()).isEqualByComparingTo("9.00");

        PedidoResumenResponse r2 = resultado.getContent().get(1);
        assertThat(r2.id()).isEqualTo(2L);
        assertThat(r2.nombreCliente()).isEqualTo("Beto");
        assertThat(r2.prioridad()).isEqualTo(PrioridadPedido.NORMAL);
        assertThat(r2.estado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(r2.fechaCreacion()).isEqualTo(p2.getFechaCreacion());
        assertThat(r2.total()).isEqualByComparingTo("2.00");

        verify(repo).findByEstado(EstadoPedido.PENDIENTE, pageable);
        verifyNoMoreInteractions(repo);
    }

    @Test
    @DisplayName("listarPorEstado: rechaza estado nulo")
    void listarPorEstadoRechazaEstadoNulo() {
        Pageable pageable = PageRequest.of(0, 10);

        assertThatThrownBy(() -> service.listarPorEstado(null, pageable))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("estado");

        verifyNoInteractions(repo);
    }

    @Test
    @DisplayName("listarPorEstado: rechaza pageable nulo")
    void listarPorEstadoRechazaPageableNulo() {
        assertThatThrownBy(() -> service.listarPorEstado(EstadoPedido.PENDIENTE, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("page");

        verifyNoInteractions(repo);
    }

    // ---------------------------------------------------------------- verSiguienteEnCola

    @Test
    @DisplayName("verSiguienteEnCola: devuelve Optional.empty cuando la cola está vacía")
    void verSiguienteEnColaVacia() {
        assertThat(service.verSiguienteEnCola()).isEmpty();

        verifyNoInteractions(repo);
    }

    @Test
    @DisplayName("verSiguienteEnCola: atiende primero al URGENTE aunque haya llegado después que dos NORMAL")
    void verSiguienteEnColaPriorizaUrgente() {
        Pedido normalAntiguo = pedidoConId(1L, "Normal antiguo", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        asignarFechaCreacion(normalAntiguo, LocalDateTime.of(2026, 1, 1, 8, 0));
        Pedido normalReciente = pedidoConId(2L, "Normal reciente", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        asignarFechaCreacion(normalReciente, LocalDateTime.of(2026, 1, 1, 9, 0));
        Pedido urgente = pedidoConId(3L, "Urgente", PrioridadPedido.URGENTE, EstadoPedido.PENDIENTE);
        asignarFechaCreacion(urgente, LocalDateTime.of(2026, 1, 1, 10, 0));
        colaDespacho().addAll(List.of(normalReciente, urgente, normalAntiguo));
        when(repo.findByIdConDetalles(3L)).thenReturn(Optional.of(urgente));

        Optional<PedidoResponse> resultado = service.verSiguienteEnCola();

        assertThat(resultado).isPresent();
        assertThat(resultado.get().id()).isEqualTo(3L);
        assertThat(resultado.get().prioridad()).isEqualTo(PrioridadPedido.URGENTE);
        assertThat(colaDespacho()).hasSize(3);
        verify(repo).findByIdConDetalles(3L);
        verifyNoMoreInteractions(repo);
    }

    @Test
    @DisplayName("verSiguienteEnCola: desempata dos NORMAL por fechaCreacion FIFO")
    void verSiguienteEnColaDesempateFifo() {
        Pedido normalAntiguo = pedidoConId(1L, "Normal antiguo", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        asignarFechaCreacion(normalAntiguo, LocalDateTime.of(2026, 1, 1, 8, 0));
        Pedido normalReciente = pedidoConId(2L, "Normal reciente", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        asignarFechaCreacion(normalReciente, LocalDateTime.of(2026, 1, 1, 9, 0));
        colaDespacho().addAll(List.of(normalReciente, normalAntiguo));
        when(repo.findByIdConDetalles(1L)).thenReturn(Optional.of(normalAntiguo));

        Optional<PedidoResponse> resultado = service.verSiguienteEnCola();

        assertThat(resultado).isPresent();
        assertThat(resultado.get().id()).isEqualTo(1L);
        assertThat(resultado.get().nombreCliente()).isEqualTo("Normal antiguo");
        verify(repo).findByIdConDetalles(1L);
        verifyNoMoreInteractions(repo);
    }

    @Test
    @DisplayName("verSiguienteEnCola: devuelve Optional.empty si el pedido de la cola ya no existe en el repositorio")
    void verSiguienteEnColaPedidoNoEncontradoEnRepositorio() {
        Pedido pedido = pedidoConId(5L, "Ana", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        colaDespacho().offer(pedido);
        when(repo.findByIdConDetalles(5L)).thenReturn(Optional.empty());

        assertThat(service.verSiguienteEnCola()).isEmpty();
    }

    // ---------------------------------------------------------------- despacharSiguienteParaPreparacion

    @Test
    @DisplayName("despacharSiguienteParaPreparacion: devuelve Optional.empty cuando la cola está vacía")
    void despacharColaVacia() {
        assertThat(service.despacharSiguienteParaPreparacion()).isEmpty();

        verifyNoInteractions(repo);
        assertThat(bitacora()).isEmpty();
    }

    @Test
    @DisplayName("despacharSiguienteParaPreparacion: saca el URGENTE de la cola, avanza a EN_PREPARACION y registra bitácora")
    void despacharSiguienteExitoso() {
        Pedido normal = pedidoConId(1L, "Normal", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        asignarFechaCreacion(normal, LocalDateTime.of(2026, 1, 1, 8, 0));
        Pedido encoladoUrgente = pedidoConId(2L, "Ana", PrioridadPedido.URGENTE, EstadoPedido.PENDIENTE);
        asignarFechaCreacion(encoladoUrgente, LocalDateTime.of(2026, 1, 1, 9, 0));
        Pedido enBd = pedidoConId(2L, "Ana", PrioridadPedido.URGENTE, EstadoPedido.PENDIENTE);
        colaDespacho().addAll(List.of(normal, encoladoUrgente));
        when(repo.findByIdConDetalles(2L)).thenReturn(Optional.of(enBd));
        when(repo.save(enBd)).thenReturn(enBd);

        Optional<PedidoResponse> resultado = service.despacharSiguienteParaPreparacion();

        assertThat(resultado).isPresent();
        assertThat(resultado.get().id()).isEqualTo(2L);
        assertThat(resultado.get().estado()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(enBd.getEstado()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(colaDespacho()).containsExactly(normal);
        assertThat(bitacora()).hasSize(1);
        EventoBitacoraResponse evento = bitacora().peekFirst();
        assertThat(evento.pedidoId()).isEqualTo(2L);
        assertThat(evento.estadoAnterior()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(evento.estadoNuevo()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(evento.clienteNombre()).isEqualTo("Ana");
        verify(repo).findByIdConDetalles(2L);
        verify(repo).save(enBd);
    }

    @Test
    @DisplayName("despacharSiguienteParaPreparacion: lanza PedidoNoEncontradoException si el pedido encolado no existe")
    void despacharPedidoInexistente() {
        Pedido encolado = pedidoConId(9L, "Ana", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        colaDespacho().offer(encolado);
        when(repo.findByIdConDetalles(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.despacharSiguienteParaPreparacion())
                .isInstanceOf(PedidoNoEncontradoException.class)
                .hasMessageContaining("No existe");

        verify(repo, never()).save(any(Pedido.class));
        assertThat(bitacora()).isEmpty();
    }

    // ---------------------------------------------------------------- avanzarEstado

    @Test
    @DisplayName("avanzarEstado: desde PENDIENTE avanza a EN_PREPARACION, lo quita de la cola y registra bitácora")
    void avanzarEstadoDesdePendiente() {
        Pedido enBd = pedidoConId(5L, "Ana", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        Pedido enCola = pedidoConId(5L, "Ana", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        Pedido otroEnCola = pedidoConId(6L, "Beto", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        colaDespacho().addAll(List.of(enCola, otroEnCola));
        when(repo.findByIdConDetalles(5L)).thenReturn(Optional.of(enBd));
        when(repo.save(enBd)).thenReturn(enBd);

        PedidoResponse response = service.avanzarEstado(5L);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.estado()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(colaDespacho()).containsExactlyInAnyOrder(otroEnCola);
        assertThat(bitacora()).hasSize(1);
        EventoBitacoraResponse evento = bitacora().peekFirst();
        assertThat(evento.pedidoId()).isEqualTo(5L);
        assertThat(evento.estadoAnterior()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(evento.estadoNuevo()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(evento.clienteNombre()).isEqualTo("Ana");
        verify(repo).findByIdConDetalles(5L);
        verify(repo).save(enBd);
    }

    @Test
    @DisplayName("avanzarEstado: desde EN_PREPARACION avanza a LISTO sin quitar pedidos de la cola")
    void avanzarEstadoDesdeEnPreparacion() {
        Pedido enBd = pedidoConId(7L, "Carla", PrioridadPedido.NORMAL, EstadoPedido.EN_PREPARACION);
        Pedido enCola = pedidoConId(7L, "Carla", PrioridadPedido.NORMAL, EstadoPedido.EN_PREPARACION);
        colaDespacho().offer(enCola);
        when(repo.findByIdConDetalles(7L)).thenReturn(Optional.of(enBd));
        when(repo.save(enBd)).thenReturn(enBd);

        PedidoResponse response = service.avanzarEstado(7L);

        assertThat(response.estado()).isEqualTo(EstadoPedido.LISTO);
        assertThat(colaDespacho()).containsExactly(enCola);
        EventoBitacoraResponse evento = bitacora().peekFirst();
        assertThat(evento.estadoAnterior()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(evento.estadoNuevo()).isEqualTo(EstadoPedido.LISTO);
        verify(repo).save(enBd);
    }

    @Test
    @DisplayName("avanzarEstado: lanza TransicionEstadoInvalidaException desde ENTREGADO sin guardar")
    void avanzarEstadoInvalidoDesdeEntregado() {
        Pedido enBd = pedidoConId(8L, "Diana", PrioridadPedido.NORMAL, EstadoPedido.ENTREGADO);
        when(repo.findByIdConDetalles(8L)).thenReturn(Optional.of(enBd));

        assertThatThrownBy(() -> service.avanzarEstado(8L))
                .isInstanceOf(TransicionEstadoInvalidaException.class);

        verify(repo, never()).save(any(Pedido.class));
        assertThat(bitacora()).isEmpty();
    }

    @Test
    @DisplayName("avanzarEstado: lanza PedidoNoEncontradoException cuando el pedido no existe")
    void avanzarEstadoPedidoInexistente() {
        when(repo.findByIdConDetalles(40L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.avanzarEstado(40L))
                .isInstanceOf(PedidoNoEncontradoException.class)
                .hasMessageContaining("no existe");

        verify(repo, never()).save(any(Pedido.class));
    }

    @ParameterizedTest
    @MethodSource("idsInvalidos")
    @DisplayName("avanzarEstado: rechaza id nulo o menor o igual a cero")
    void avanzarEstadoRechazaIdInvalido(Long id) {
        assertThatThrownBy(() -> service.avanzarEstado(id))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Id");

        verifyNoInteractions(repo);
    }

    // ---------------------------------------------------------------- cancelarPedido

    @Test
    @DisplayName("cancelarPedido: desde PENDIENTE cancela, lo quita de la cola y registra bitácora")
    void cancelarPedidoDesdePendiente() {
        Pedido enBd = pedidoConId(11L, "Ana", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        Pedido enCola = pedidoConId(11L, "Ana", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        Pedido otroEnCola = pedidoConId(12L, "Beto", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        colaDespacho().addAll(List.of(enCola, otroEnCola));
        when(repo.findByIdConDetalles(11L)).thenReturn(Optional.of(enBd));
        when(repo.save(enBd)).thenReturn(enBd);

        PedidoResponse response = service.cancelarPedido(11L);

        assertThat(response.id()).isEqualTo(11L);
        assertThat(response.estado()).isEqualTo(EstadoPedido.CANCELADO);
        assertThat(colaDespacho()).containsExactlyInAnyOrder(otroEnCola);
        assertThat(bitacora()).hasSize(1);
        EventoBitacoraResponse evento = bitacora().peekFirst();
        assertThat(evento.pedidoId()).isEqualTo(11L);
        assertThat(evento.estadoAnterior()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(evento.estadoNuevo()).isEqualTo(EstadoPedido.CANCELADO);
        assertThat(evento.clienteNombre()).isEqualTo("Ana");
        verify(repo).save(enBd);
    }

    @Test
    @DisplayName("cancelarPedido: desde EN_PREPARACION cancela y registra bitácora")
    void cancelarPedidoDesdeEnPreparacion() {
        Pedido enBd = pedidoConId(13L, "Carla", PrioridadPedido.URGENTE, EstadoPedido.EN_PREPARACION);
        when(repo.findByIdConDetalles(13L)).thenReturn(Optional.of(enBd));
        when(repo.save(enBd)).thenReturn(enBd);

        PedidoResponse response = service.cancelarPedido(13L);

        assertThat(response.estado()).isEqualTo(EstadoPedido.CANCELADO);
        EventoBitacoraResponse evento = bitacora().peekFirst();
        assertThat(evento.estadoAnterior()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(evento.estadoNuevo()).isEqualTo(EstadoPedido.CANCELADO);
        verify(repo).save(enBd);
    }

    @ParameterizedTest
    @EnumSource(value = EstadoPedido.class, names = {"LISTO", "ENTREGADO", "CANCELADO"})
    @DisplayName("cancelarPedido: lanza TransicionEstadoInvalidaException desde LISTO, ENTREGADO o CANCELADO")
    void cancelarPedidoEstadoInvalido(EstadoPedido estadoInicial) {
        Pedido enBd = pedidoConId(14L, "Diana", PrioridadPedido.NORMAL, estadoInicial);
        Pedido enCola = pedidoConId(14L, "Diana", PrioridadPedido.NORMAL, estadoInicial);
        colaDespacho().offer(enCola);
        when(repo.findByIdConDetalles(14L)).thenReturn(Optional.of(enBd));

        assertThatThrownBy(() -> service.cancelarPedido(14L))
                .isInstanceOf(TransicionEstadoInvalidaException.class);

        verify(repo, never()).save(any(Pedido.class));
        assertThat(bitacora()).isEmpty();
        assertThat(colaDespacho()).containsExactly(enCola);
    }

    @Test
    @DisplayName("cancelarPedido: lanza PedidoNoEncontradoException cuando el pedido no existe")
    void cancelarPedidoInexistente() {
        when(repo.findByIdConDetalles(55L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cancelarPedido(55L))
                .isInstanceOf(PedidoNoEncontradoException.class)
                .hasMessageContaining("no existe");

        verify(repo, never()).save(any(Pedido.class));
    }

    @ParameterizedTest
    @MethodSource("idsInvalidos")
    @DisplayName("cancelarPedido: rechaza id nulo o menor o igual a cero")
    void cancelarPedidoRechazaIdInvalido(Long id) {
        assertThatThrownBy(() -> service.cancelarPedido(id))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Id");

        verifyNoInteractions(repo);
    }

    // ---------------------------------------------------------------- bitácora y carga inicial

    @Test
    @DisplayName("obtenerBitacoraReciente: devuelve lista vacía al iniciar")
    void bitacoraInicialVacia() {
        assertThat(service.obtenerBitacoraReciente()).isEmpty();
    }

    @Test
    @DisplayName("obtenerBitacoraReciente: conserva máximo 10 eventos con el más reciente en el índice 0")
    void bitacoraMaximoDiezEventos() {
        AtomicLong secuencia = new AtomicLong();
        when(repo.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            asignarId(pedido, secuencia.incrementAndGet());
            return pedido;
        });

        for (int i = 1; i <= 11; i++) {
            service.crearPedido(new CrearPedidoRequest(
                    "Cliente " + i,
                    PrioridadPedido.NORMAL,
                    List.of(new DetallePedidoRequest("Producto", 1, new BigDecimal("1.00")))));
        }

        List<EventoBitacoraResponse> eventos = service.obtenerBitacoraReciente();

        assertThat(eventos).hasSize(10);
        assertThat(eventos.get(0).pedidoId()).isEqualTo(11L);
        assertThat(eventos.get(0).clienteNombre()).isEqualTo("Cliente 11");
        assertThat(eventos.get(0).estadoAnterior()).isNull();
        assertThat(eventos.get(0).estadoNuevo()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(eventos.get(9).pedidoId()).isEqualTo(2L);
        assertThat(eventos.get(9).clienteNombre()).isEqualTo("Cliente 2");
        assertThat(eventos).extracting(EventoBitacoraResponse::pedidoId)
                .containsExactly(11L, 10L, 9L, 8L, 7L, 6L, 5L, 4L, 3L, 2L);
        assertThat(colaDespacho()).hasSize(11);
    }

    @Test
    @DisplayName("obtenerBitacoraReciente: devuelve una copia inmutable de la bitácora")
    void bitacoraDevuelveCopiaInmutable() {
        List<EventoBitacoraResponse> eventos = service.obtenerBitacoraReciente();

        assertThatThrownBy(() -> eventos.add(new EventoBitacoraResponse(
                LocalDateTime.now(), 1L, null, EstadoPedido.PENDIENTE, "Ana")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("cargarColaDesdeBaseDeDatos: agrega a la cola los pedidos PENDIENTE recuperados con detalles")
    void cargarColaDesdeBaseDeDatos() {
        Pedido p1 = pedidoConId(1L, "Ana", PrioridadPedido.NORMAL, EstadoPedido.PENDIENTE);
        Pedido p2 = pedidoConId(2L, "Beto", PrioridadPedido.URGENTE, EstadoPedido.PENDIENTE);
        when(repo.findByEstadoConDetalles(EstadoPedido.PENDIENTE)).thenReturn(List.of(p1, p2));

        service.cargarColaDesdeBaseDeDatos();

        assertThat(colaDespacho()).containsExactlyInAnyOrder(p1, p2);
        verify(repo).findByEstadoConDetalles(EstadoPedido.PENDIENTE);
    }

    // ---------------------------------------------------------------- helpers

    private static Pedido pedidoConId(long id, String cliente, PrioridadPedido prioridad, EstadoPedido estado) {
        Pedido pedido = new Pedido(cliente, prioridad);
        asignarId(pedido, id);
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

    private static void asignarId(Pedido pedido, long id) {
        ReflectionTestUtils.setField(pedido, "id", id);
    }

    private static void asignarFechaCreacion(Pedido pedido, LocalDateTime fechaCreacion) {
        ReflectionTestUtils.setField(pedido, "fechaCreacion", fechaCreacion);
    }

    @SuppressWarnings("unchecked")
    private Queue<Pedido> colaDespacho() {
        return (Queue<Pedido>) ReflectionTestUtils.getField(service, "colaDespacho");
    }

    @SuppressWarnings("unchecked")
    private Deque<EventoBitacoraResponse> bitacora() {
        return (Deque<EventoBitacoraResponse>) ReflectionTestUtils.getField(service, "bitacora");
    }
}
