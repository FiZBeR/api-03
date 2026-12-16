package com.proyecto.repaso.pedidos_y_colas_de_despacho.services;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.CrearPedidoRequest;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.EventoBitacoraResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.PedidoResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.PedidoResumenResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface PedidoService {
    PedidoResponse crearPedido(CrearPedidoRequest request);
    PedidoResponse obtenerPorId(Long id);
    Page<PedidoResumenResponse> listarPorEstado(EstadoPedido estado, Pageable pageable);
    Optional<PedidoResponse> verSiguienteEnCola();
    Optional<PedidoResponse> despacharSiguienteParaPreparacion();
    PedidoResponse avanzarEstado(Long id);
    PedidoResponse cancelarPedido(Long id);
    List<EventoBitacoraResponse> obtenerBitacoraReciente();
}
