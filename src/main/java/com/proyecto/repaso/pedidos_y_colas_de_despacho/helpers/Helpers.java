package com.proyecto.repaso.pedidos_y_colas_de_despacho.helpers;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.DetallePedidoResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.EventoBitacoraResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.PedidoResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.DetallePedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.Pedido;

import java.util.ArrayList;
import java.util.List;

public class Helpers {
    public static PedidoResponse convertirAPedidoResponse(Pedido pedido){

        List<DetallePedidoResponse> bitacoraResponse = new ArrayList<>();

        for(DetallePedido dp : pedido.getDetalles()){
            DetallePedidoResponse bita = new DetallePedidoResponse(dp.getId(), dp.getNombreProducto(), dp.getCantidad(), dp.getPrecioUnitario(), dp.subTotal());
            bitacoraResponse.add(bita);
        }

        return new PedidoResponse(pedido.getId(), pedido.getNombreCliente(), pedido.getPrioridad(),
                pedido.getEstado(), pedido.getFechaCreacion(), pedido.getTotal(), bitacoraResponse);

    }
}
