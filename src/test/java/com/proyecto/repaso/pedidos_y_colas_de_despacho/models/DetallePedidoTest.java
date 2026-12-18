package com.proyecto.repaso.pedidos_y_colas_de_despacho.models;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DetallePedidoTest {

    @Test
    @DisplayName("Creación válida: normaliza el nombre con strip y conserva cantidad y precio")
    void creacionValida() {
        DetallePedido detalle = new DetallePedido("  Café Molido  ", 2, new BigDecimal("3.50"));

        assertThat(detalle.getId()).isNull();
        assertThat(detalle.getNombreProducto()).isEqualTo("Café Molido");
        assertThat(detalle.getCantidad()).isEqualTo(2);
        assertThat(detalle.getPrecioUnitario()).isEqualByComparingTo("3.50");
        assertThat(detalle.getPedido()).isNull();
    }

    @Test
    @DisplayName("subTotal calcula el valor exacto con BigDecimal")
    void subTotalExacto() {
        DetallePedido detalle = new DetallePedido("Teclado", 3, new BigDecimal("12.50"));

        assertThat(detalle.subTotal()).isEqualTo(new BigDecimal("37.50"));
    }

    @Test
    @DisplayName("sumarCantidad incrementa la cantidad cuando el valor es válido")
    void sumarCantidadValida() {
        DetallePedido detalle = new DetallePedido("Teclado", 3, new BigDecimal("12.50"));

        detalle.sumarCantidad(2);

        assertThat(detalle.getCantidad()).isEqualTo(5);
        assertThat(detalle.subTotal()).isEqualTo(new BigDecimal("62.50"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -10})
    @DisplayName("sumarCantidad rechaza cantidades menores o iguales a cero")
    void sumarCantidadInvalida(int cantidadExtra) {
        DetallePedido detalle = new DetallePedido("Teclado", 3, new BigDecimal("12.50"));

        assertThatThrownBy(() -> detalle.sumarCantidad(cantidadExtra))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mayor a 0");
        assertThat(detalle.getCantidad()).isEqualTo(3);
    }

    @Test
    @DisplayName("Rechaza nombre de producto nulo")
    void rechazaNombreNulo() {
        assertThatThrownBy(() -> new DetallePedido(null, 1, new BigDecimal("10.00")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nombre del producto");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\t\n"})
    @DisplayName("Rechaza nombre de producto en blanco")
    void rechazaNombreBlanco(String nombre) {
        assertThatThrownBy(() -> new DetallePedido(nombre, 1, new BigDecimal("10.00")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nombre del producto");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -5})
    @DisplayName("Rechaza cantidad menor o igual a cero")
    void rechazaCantidadInvalida(int cantidad) {
        assertThatThrownBy(() -> new DetallePedido("Mouse", cantidad, new BigDecimal("10.00")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cantidad");
    }

    @Test
    @DisplayName("Rechaza precio unitario nulo")
    void rechazaPrecioNulo() {
        assertThatThrownBy(() -> new DetallePedido("Mouse", 1, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("precio");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "-0.01"})
    @DisplayName("Rechaza precio unitario menor o igual a cero")
    void rechazaPrecioNoPositivo(String precio) {
        assertThatThrownBy(() -> new DetallePedido("Mouse", 1, new BigDecimal(precio)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("precio");
    }
}
