package com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.PrioridadPedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PedidoResumenResponse(
        Long id,
        String nombreCliente,
        PrioridadPedido prioridad,
        EstadoPedido estado,
        LocalDateTime fechaCreacion,
        BigDecimal total
) {
}
