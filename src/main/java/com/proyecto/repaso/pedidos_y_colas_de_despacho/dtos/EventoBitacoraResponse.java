package com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;

import java.time.LocalDateTime;

public record EventoBitacoraResponse(
        LocalDateTime fechaHora,
        Long pedidoId,
        EstadoPedido estadoAnterior,
        EstadoPedido estadoNuevo,
        String clienteNombre
) {
}
