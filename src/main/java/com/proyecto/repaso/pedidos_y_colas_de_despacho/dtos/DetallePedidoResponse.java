package com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos;

import java.math.BigDecimal;

public record DetallePedidoResponse(
        Long id,
        String nombreProducto,
        Integer cantidad,
        BigDecimal precioUnitario,
        BigDecimal subtotal
) {
}
