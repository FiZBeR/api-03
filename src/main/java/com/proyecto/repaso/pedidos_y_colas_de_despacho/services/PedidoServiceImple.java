package com.proyecto.repaso.pedidos_y_colas_de_despacho.services;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.*;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.exceptions.PedidoNoEncontradoException;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.DetallePedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.Pedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.repositories.PedidoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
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
    public PedidoResponse crearPedido(CrearPedidoRequest request){
        if(request.nombreCliente() == null || request.nombreCliente().isBlank()) {
            throw new IllegalArgumentException("El nombre del cliente es obligatorio");
        }

        if(request.prioridad() == null ) {
            throw new IllegalArgumentException("La prioridad es obligatorio");
        }

        if(request.detalles() == null || request.detalles().isEmpty()) {
            throw new IllegalArgumentException("El detalle del pedido es obligatorio");
        }

        String clienteNombre = request.nombreCliente().strip();

        Pedido pd = new Pedido(clienteNombre, request.prioridad());

        for (DetallePedidoRequest dr : request.detalles()) {
            DetallePedido detalle = new DetallePedido(
                    dr.nombreProducto(), dr.cantidad(), dr.precioUnitario());
            pd.agregarDetalle(detalle);
        }

        repo.save(pd);

        colaDespacho.offer(pd);

        EventoBitacoraResponse eb = new EventoBitacoraResponse(LocalDateTime.now(), pd.getId(), null, EstadoPedido.PENDIENTE, clienteNombre);

        if (bitacora.size() == LIMITE_BITACORA) {
            bitacora.removeLast();
        }

        bitacora.addFirst(eb);

        List<DetallePedidoResponse> bitacora = convertirDetalles(pd);

        PedidoResponse pr = new PedidoResponse(pd.getId(), pd.getNombreCliente(), pd.getPrioridad(),
                pd.getEstado(), pd.getFechaCreacion(), pd.getTotal(), bitacora);
        return pr;
    }

    @Override
    @Transactional(readOnly = true)
    public PedidoResponse obtenerPorId(Long id){
        if(id == null || id == 0){
            throw new IllegalArgumentException("El Id no es valido");
        }

        Pedido pedido = repo.findByIdConDetalles(id).orElseThrow(() -> new PedidoNoEncontradoException("No existe el pedido con id: " + id));
        List<DetallePedidoResponse> bitacora = convertirDetalles(pedido);

        return new PedidoResponse(pedido.getId(), pedido.getNombreCliente(), pedido.getPrioridad(),
                pedido.getEstado(), pedido.getFechaCreacion(), pedido.getTotal(), bitacora);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PedidoResumenResponse> listarPorEstado(EstadoPedido estado, Pageable pageable){

        if(estado == null){
            throw new IllegalArgumentException("El estado no es valido");
        }

        if(pageable == null){
            throw  new IllegalArgumentException("El pageble no es valido");
        }

        Page<Pedido> paginaPedidos = repo.findByEstado(estado, pageable);

        return paginaPedidos.map(p -> new PedidoResumenResponse(
                p.getId(),
                p.getNombreCliente(),
                p.getPrioridad(),
                p.getEstado(),
                p.getFechaCreacion(),
                p.getTotal()
        ));

    }

    @Override
    public Optional<PedidoResponse> verSiguienteEnCola(){
        Pedido pedido = Optional.ofNullable(colaDespacho.peek()).orElseThrow(() -> new PedidoNoEncontradoException("El pedido no encontrado"));
        List<DetallePedidoResponse> bitacora = convertirDetalles(pedido);

        PedidoResponse pdr = new PedidoResponse(pedido.getId(), pedido.getNombreCliente(), pedido.getPrioridad(),
                pedido.getEstado(), pedido.getFechaCreacion(), pedido.getTotal(), bitacora);

        return Optional.ofNullable(pdr);
    }

    @Override
    @Transactional
    public Optional<PedidoResponse> despacharSiguienteParaPreparacion(){
        Pedido pd = colaDespacho.poll();

        if(pd == null) {
            return Optional.empty();
        }

        EstadoPedido epa = pd.getEstado();
        pd.avanzarEstado();

        repo.save(pd);

        EventoBitacoraResponse eb = new EventoBitacoraResponse(LocalDateTime.now(), pd.getId(), epa, pd.getEstado(), pd.getNombreCliente());

        if (bitacora.size() == LIMITE_BITACORA) {
            bitacora.removeLast();
        }

        bitacora.addFirst(eb);

        List<DetallePedidoResponse> bitacora = convertirDetalles(pd);
        PedidoResponse pdr = new PedidoResponse(pd.getId(), pd.getNombreCliente(), pd.getPrioridad(),
                pd.getEstado(), pd.getFechaCreacion(), pd.getTotal(), bitacora);

        return Optional.ofNullable(pdr);

    }

    @Override
    @Transactional
    public PedidoResponse avanzarEstado(Long id){

    }

    @Override
    @Transactional
    public PedidoResponse cancelarPedido(Long id){

    }

    @Override
    public List<EventoBitacoraResponse> obtenerBitacoraReciente(){
        return List.copyOf(bitacora);
    }

    private List<DetallePedidoResponse> convertirDetalles(Pedido pd){
        List<DetallePedidoResponse> bitacoraResponse = new ArrayList<>();

        for(DetallePedido dp : pd.getDetalles()){
            DetallePedidoResponse bita = new DetallePedidoResponse(dp.getId(), dp.getNombreProducto(), dp.getCantidad(), dp.getPrecioUnitario(), dp.subTotal());
            bitacoraResponse.add(bita);
        }

        return bitacoraResponse;
    }

}
