package com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record DetallePedidoRequest(
        @NotBlank(message = "El nombre del producto es obligatorio")
        String nombreProducto,

        @NotNull @Positive(message = "La cantidad debe ser mayor a 0")
        Integer cantidad,

        @NotNull @Positive(message = "El precio unitario debe ser mayor a 0")
        BigDecimal precioUnitario
) {
}
