package com.proyecto.repaso.pedidos_y_colas_de_despacho.models;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.exceptions.TransicionEstadoInvalidaException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PedidoTest {

    @Test
    @DisplayName("Construcción válida: estado inicial PENDIENTE, total cero, cliente normalizado y fecha asignada")
    void construccionValida() {
        LocalDateTime antes = LocalDateTime.now();

        Pedido pedido = new Pedido("  Juan Pérez  ", PrioridadPedido.URGENTE);

        LocalDateTime despues = LocalDateTime.now();
        assertThat(pedido.getId()).isNull();
        assertThat(pedido.getNombreCliente()).isEqualTo("Juan Pérez");
        assertThat(pedido.getPrioridad()).isEqualTo(PrioridadPedido.URGENTE);
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(pedido.getTotal()).isEqualTo(BigDecimal.ZERO);
        assertThat(pedido.getDetalles()).isEmpty();
        assertThat(pedido.getFechaCreacion())
                .isNotNull()
                .isBetween(antes, despues);
    }

    @Test
    @DisplayName("Rechaza cliente nulo")
    void rechazaClienteNulo() {
        assertThatThrownBy(() -> new Pedido(null, PrioridadPedido.NORMAL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cliente");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    @DisplayName("Rechaza cliente vacío o en blanco")
    void rechazaClienteBlanco(String cliente) {
        assertThatThrownBy(() -> new Pedido(cliente, PrioridadPedido.NORMAL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cliente");
    }

    @Test
    @DisplayName("Rechaza prioridad nula")
    void rechazaPrioridadNula() {
        assertThatThrownBy(() -> new Pedido("Ana", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("prioridad");
    }

    @Test
    @DisplayName("agregarDetalle: agrega el detalle, enlaza bidireccionalmente y suma el total")
    void agregarDetalleValido() {
        Pedido pedido = new Pedido("Ana", PrioridadPedido.NORMAL);
        DetallePedido detalle = new DetallePedido("Mouse", 2, new BigDecimal("10.00"));

        pedido.agregarDetalle(detalle);

        assertThat(pedido.getDetalles()).containsExactly(detalle);
        assertThat(detalle.getPedido()).isSameAs(pedido);
        assertThat(pedido.getTotal()).isEqualTo(new BigDecimal("20.00"));
    }

    @Test
    @DisplayName("agregarDetalle: consolida productos repetidos ignorando mayúsculas y espacios")
    void agregarDetalleConsolidaProductosRepetidos() {
        Pedido pedido = new Pedido("Ana", PrioridadPedido.URGENTE);
        DetallePedido primero = new DetallePedido("  Laptop  ", 1, new BigDecimal("100.00"));
        DetallePedido repetido = new DetallePedido("LAPTOP", 2, new BigDecimal("100.00"));

        pedido.agregarDetalle(primero);
        pedido.agregarDetalle(repetido);

        assertThat(pedido.getDetalles()).hasSize(1);
        DetallePedido consolidado = pedido.getDetalles().get(0);
        assertThat(consolidado.getNombreProducto()).isEqualTo("Laptop");
        assertThat(consolidado.getCantidad()).isEqualTo(3);
        assertThat(consolidado.getPedido()).isSameAs(pedido);
        assertThat(consolidado.subTotal()).isEqualTo(new BigDecimal("300.00"));
        assertThat(pedido.getTotal()).isEqualTo(new BigDecimal("300.00"));
    }

    @Test
    @DisplayName("agregarDetalle: suma el total exacto de productos distintos")
    void agregarDetalleSumaTotalDeProductosDistintos() {
        Pedido pedido = new Pedido("Ana", PrioridadPedido.NORMAL);

        pedido.agregarDetalle(new DetallePedido("Café", 2, new BigDecimal("5.50")));
        pedido.agregarDetalle(new DetallePedido("Pan", 1, new BigDecimal("3.25")));

        assertThat(pedido.getDetalles()).hasSize(2);
        assertThat(pedido.getTotal()).isEqualTo(new BigDecimal("14.25"));
    }

    @Test
    @DisplayName("agregarDetalle: rechaza detalle nulo")
    void agregarDetalleRechazaNulo() {
        Pedido pedido = new Pedido("Ana", PrioridadPedido.NORMAL);

        assertThatThrownBy(() -> pedido.agregarDetalle(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nulo");
        assertThat(pedido.getDetalles()).isEmpty();
        assertThat(pedido.getTotal()).isEqualTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("agregarDetalle: rechaza mismo producto con distinto precio y no altera el pedido")
    void agregarDetalleRechazaMismoProductoConPrecioDistinto() {
        Pedido pedido = new Pedido("Ana", PrioridadPedido.NORMAL);
        pedido.agregarDetalle(new DetallePedido("Café", 2, new BigDecimal("5.00")));

        DetallePedido conOtroPrecio = new DetallePedido("  café ", 1, new BigDecimal("6.00"));
        assertThatThrownBy(() -> pedido.agregarDetalle(conOtroPrecio))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("precios");

        assertThat(pedido.getDetalles()).hasSize(1);
        assertThat(pedido.getDetalles().get(0).getCantidad()).isEqualTo(2);
        assertThat(pedido.getTotal()).isEqualTo(new BigDecimal("10.00"));
    }

    @Test
    @DisplayName("Máquina de estados: PENDIENTE -> EN_PREPARACION -> LISTO -> ENTREGADO")
    void maquinaDeEstadosCompleta() {
        Pedido pedido = new Pedido("Ana", PrioridadPedido.NORMAL);

        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.PENDIENTE);
        pedido.avanzarEstado();
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.EN_PREPARACION);
        pedido.avanzarEstado();
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.LISTO);
        pedido.avanzarEstado();
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.ENTREGADO);
    }

    @ParameterizedTest
    @EnumSource(value = EstadoPedido.class, names = {"PENDIENTE", "EN_PREPARACION"})
    @DisplayName("cancelarPedido: permite cancelar desde PENDIENTE o EN_PREPARACION")
    void cancelarDesdeEstadosPermitidos(EstadoPedido estadoInicial) {
        Pedido pedido = pedidoEnEstado(estadoInicial);

        pedido.cancelarPedido();

        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.CANCELADO);
    }

    @ParameterizedTest
    @EnumSource(value = EstadoPedido.class, names = {"ENTREGADO", "CANCELADO"})
    @DisplayName("avanzarEstado: lanza TransicionEstadoInvalidaException desde ENTREGADO o CANCELADO")
    void avanzarEstadoInvalido(EstadoPedido estadoInicial) {
        Pedido pedido = pedidoEnEstado(estadoInicial);

        assertThatThrownBy(pedido::avanzarEstado)
                .isInstanceOf(TransicionEstadoInvalidaException.class);
        assertThat(pedido.getEstado()).isEqualTo(estadoInicial);
    }

    @ParameterizedTest
    @EnumSource(value = EstadoPedido.class, names = {"LISTO", "ENTREGADO", "CANCELADO"})
    @DisplayName("cancelarPedido: lanza TransicionEstadoInvalidaException desde LISTO, ENTREGADO o CANCELADO")
    void cancelarEstadoInvalido(EstadoPedido estadoInicial) {
        Pedido pedido = pedidoEnEstado(estadoInicial);

        assertThatThrownBy(pedido::cancelarPedido)
                .isInstanceOf(TransicionEstadoInvalidaException.class);
        assertThat(pedido.getEstado()).isEqualTo(estadoInicial);
    }

    @Test
    @DisplayName("equals/hashCode: dos pedidos nuevos distintos con id nulo no son iguales")
    void pedidosNuevosConIdNuloNoSonIguales() {
        Pedido pedido1 = new Pedido("Ana", PrioridadPedido.NORMAL);
        Pedido pedido2 = new Pedido("Ana", PrioridadPedido.NORMAL);

        assertThat(pedido1.getId()).isNull();
        assertThat(pedido2.getId()).isNull();
        assertThat(pedido1).isNotEqualTo(pedido2);
        assertThat(pedido2).isNotEqualTo(pedido1);
        assertThat(pedido1).isEqualTo(pedido1);
        assertThat(pedido1).isNotEqualTo(null);
        assertThat(pedido1).isNotEqualTo("otro tipo");
    }

    @Test
    @DisplayName("equals/hashCode: dos instancias con el mismo id no nulo son iguales y comparten hashCode")
    void pedidosConMismoIdNoNuloSonIguales() throws Exception {
        Pedido pedido1 = new Pedido("Ana", PrioridadPedido.NORMAL);
        Pedido pedido2 = new Pedido("Beto", PrioridadPedido.URGENTE);
        asignarId(pedido1, 15L);
        asignarId(pedido2, 15L);

        assertThat(pedido1).isEqualTo(pedido2);
        assertThat(pedido2).isEqualTo(pedido1);
        assertThat(pedido1.hashCode()).isEqualTo(pedido2.hashCode());
    }

    @Test
    @DisplayName("equals/hashCode: instancias con distinto id o una con id nulo no son iguales")
    void pedidosConDistintoIdNoSonIguales() throws Exception {
        Pedido pedido1 = new Pedido("Ana", PrioridadPedido.NORMAL);
        Pedido pedido2 = new Pedido("Ana", PrioridadPedido.NORMAL);
        Pedido pedido3 = new Pedido("Ana", PrioridadPedido.NORMAL);
        asignarId(pedido1, 1L);
        asignarId(pedido2, 2L);

        assertThat(pedido1).isNotEqualTo(pedido2);
        assertThat(pedido1).isNotEqualTo(pedido3);
        assertThat(pedido3).isNotEqualTo(pedido1);
    }

    private Pedido pedidoEnEstado(EstadoPedido estadoObjetivo) {
        Pedido pedido = new Pedido("Cliente", PrioridadPedido.NORMAL);
        while (pedido.getEstado() != estadoObjetivo) {
            if (estadoObjetivo == EstadoPedido.CANCELADO) {
                pedido.cancelarPedido();
            } else {
                pedido.avanzarEstado();
            }
        }
        return pedido;
    }

    private static void asignarId(Pedido pedido, Long id) throws ReflectiveOperationException {
        Field field = Pedido.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(pedido, id);
    }
}
