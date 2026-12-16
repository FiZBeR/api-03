package com.proyecto.repaso.pedidos_y_colas_de_despacho.services;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.CrearPedidoRequest;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.EventoBitacoraResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.PedidoResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.PedidoResumenResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.Pedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.repositories.PedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class PedidoServiceImple implements PedidoService{

    private static final int LIMITE_BITACORA = 10;
    private final PedidoRepository repo;
    private final Queue<Pedido> colaDespacho;
    private final Deque<EventoBitacoraResponse> bitacora;

    public PedidoServiceImple(PedidoRepository repo) {
        if(repo == null) {
            throw new IllegalArgumentException("El repositorio es obligatorio");
        }

        this.repo = repo;
        this.colaDespacho = new PriorityQueue<>(
                Comparator.comparing(Pedido::getPrioridad)
                        .thenComparing(Pedido::getFechaCreacion));
        this.bitacora = new ArrayDeque<>();

    }

    @Override
    @Transactional
    PedidoResponse crearPedido(CrearPedidoRequest request){

    }

    @Override
    @Transactional(readOnly = true)
    PedidoResponse obtenerPorId(Long id){

    }

    @Override
    @Transactional(readOnly = true)
    Page<PedidoResumenResponse> listarPorEstado(EstadoPedido estado, Pageable pageable){

    }

    @Override
    Optional<PedidoResponse> verSiguienteEnCola(){

    }

    @Override
    @Transactional
    Optional<PedidoResponse> despacharSiguienteParaPreparacion(){

    }

    @Override
    @Transactional
    PedidoResponse avanzarEstado(Long id){

    }

    @Override
    @Transactional
    PedidoResponse cancelarPedido(Long id){

    }

    @Override
    List<EventoBitacoraResponse> obtenerBitacoraReciente(){

    }

}
