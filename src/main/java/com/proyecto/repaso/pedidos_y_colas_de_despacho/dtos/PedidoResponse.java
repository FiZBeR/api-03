package com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.PrioridadPedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoResponse(
        Long id,
        String nombreCliente,
        PrioridadPedido prioridad,
        EstadoPedido estado,
        LocalDateTime fechaCreacion,
        BigDecimal total,
        List<DetallePedidoResponse> detalles
) {
}
