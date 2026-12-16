package com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.PrioridadPedido;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record CrearPedidoRequest(
        @NotBlank(message = "El nombre del cliente es obligatorio")
        String nombreCliente,

        @NotNull(message = "La prioridad es obligatoria")
        PrioridadPedido prioridad,

        @NotEmpty(message = "El pedido debe tener al menos un detalle")
        @Valid List<DetallePedidoRequest> detalles
) {
}
