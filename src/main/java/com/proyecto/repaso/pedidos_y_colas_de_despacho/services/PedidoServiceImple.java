package com.proyecto.repaso.pedidos_y_colas_de_despacho.services;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.*;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.exceptions.PedidoNoEncontradoException;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.helpers.Helpers;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.DetallePedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.Pedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.repositories.PedidoRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

import static com.proyecto.repaso.pedidos_y_colas_de_despacho.helpers.Helpers.convertirAPedidoResponse;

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


    @PostConstruct
    void cargarColaDesdeBaseDeDatos() {
        List<Pedido> pendientes = repo.findByEstadoConDetalles(EstadoPedido.PENDIENTE);
        colaDespacho.addAll(pendientes);
    }


    //------------------------------------ Listo ----------------------------------------
    @Override
    @Transactional
    public PedidoResponse crearPedido(CrearPedidoRequest request){

        // Validar datos
        if(request == null){
            throw new IllegalArgumentException("La request no es valida");
        }

        if(request.nombreCliente() == null || request.nombreCliente().isBlank()) {
            throw new IllegalArgumentException("El nombre del cliente es obligatorio");
        }

        if(request.prioridad() == null ) {
            throw new IllegalArgumentException("La prioridad es obligatorio");
        }

        if(request.detalles() == null || request.detalles().isEmpty()) {
            throw new IllegalArgumentException("El detalle del pedido es obligatorio");
        }

        // Normalizar nombre del cliente
        String clienteNombre = request.nombreCliente().strip();

        // Crear Detalles
        Pedido pd = new Pedido(clienteNombre, request.prioridad());
        for (DetallePedidoRequest dr : request.detalles()) {
            if (dr == null || dr.cantidad() == null) {
                throw new IllegalArgumentException("El detalle del pedido no es valido");
            }
            DetallePedido detalle = new DetallePedido(
                    dr.nombreProducto(), dr.cantidad(), dr.precioUnitario());
            pd.agregarDetalle(detalle);
        }

        // Guardar en Base de datos y en la cola de despacho
        Pedido pedidoGuardado = repo.save(pd);
        colaDespacho.offer(pedidoGuardado);

        // Crear evento para la bitacora
        EventoBitacoraResponse eb = new EventoBitacoraResponse(LocalDateTime.now(), pedidoGuardado.getId(), null, EstadoPedido.PENDIENTE, pedidoGuardado.getNombreCliente());

        // Comprobar que la bitacora tiene espacio
        if (bitacora.size() == LIMITE_BITACORA) {
            bitacora.removeLast();
        }

        // Agregar evento a la bitacora
        bitacora.addFirst(eb);

        // Convertir respuesta al tipo de return
        return convertirAPedidoResponse(pedidoGuardado);
    }




    //------------------------------------- Listo ----------------------------------------
    @Override
    @Transactional(readOnly = true)
    public PedidoResponse obtenerPorId(Long id){
        // Validar el id
        if(id == null || id <= 0){
            throw new IllegalArgumentException("El Id no es valido");
        }

        // Buscar el Id
        Pedido pedido = repo.findByIdConDetalles(id).orElseThrow(() -> new PedidoNoEncontradoException("No existe el pedido con id: " + id));

        // Convertir a PedidoResponse
        return convertirAPedidoResponse(pedido);
    }



    //-----------------------------------------------------------------------------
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



    //-------------------------------------- Listo ---------------------------------------
    @Override
    @Transactional(readOnly = true)
    public Optional<PedidoResponse> verSiguienteEnCola(){
        Pedido siguiente = colaDespacho.peek();

        if(siguiente == null){
            return Optional.empty();
        }

        return repo.findByIdConDetalles(siguiente.getId())
                .map(Helpers::convertirAPedidoResponse);
    }



    //---------------------------------------- Listo -------------------------------------
    @Override
    @Transactional
    public Optional<PedidoResponse> despacharSiguienteParaPreparacion(){
        Pedido pd = colaDespacho.poll();

        if(pd == null) {
            return Optional.empty();
        }

        Pedido pedido = repo.findByIdConDetalles(pd.getId())
                .orElseThrow(() -> new PedidoNoEncontradoException("No existe el pedido"));

        EstadoPedido estadoAnterior = pedido.getEstado();
        pedido.avanzarEstado();
        Pedido pedidoActual = repo.save(pedido);

        registrarEvento(pedidoActual.getId(), estadoAnterior, pedidoActual.getEstado(), pedidoActual.getNombreCliente());
        return Optional.of(convertirAPedidoResponse(pedidoActual));

    }



    //----------------------------------------- Listo ------------------------------------
    @Override
    @Transactional
    public PedidoResponse avanzarEstado(Long id){

        if(id == null || id <= 0) {
            throw new IllegalArgumentException("El Id es obligatorio");
        }

        Pedido pedido = repo.findByIdConDetalles(id)
                .orElseThrow(() -> new PedidoNoEncontradoException("El pedido no existe"));

        EstadoPedido estadoAnterior = pedido.getEstado();
        pedido.avanzarEstado();
        if(estadoAnterior == EstadoPedido.PENDIENTE) {
            colaDespacho.remove(pedido);
        }

        Pedido pedidoAct = repo.save(pedido);
        registrarEvento(pedidoAct.getId(), estadoAnterior, pedidoAct.getEstado(), pedidoAct.getNombreCliente());
        return convertirAPedidoResponse(pedido);
    }



    //------------------------------------------ Listo -----------------------------------
    @Override
    @Transactional
    public PedidoResponse cancelarPedido(Long id){

        if(id == null || id <= 0) {
            throw new IllegalArgumentException("El Id es obligatorio");
        }

        Pedido pedido = repo.findByIdConDetalles(id)
                .orElseThrow(() -> new PedidoNoEncontradoException("El pedido no existe"));

        EstadoPedido estadoAnterior = pedido.getEstado();
        pedido.cancelarPedido();
        colaDespacho.remove(pedido);

        Pedido pedidoAct = repo.save(pedido);
        registrarEvento(pedidoAct.getId(), estadoAnterior, pedidoAct.getEstado(), pedidoAct.getNombreCliente());
        return convertirAPedidoResponse(pedido);
    }



    //------------------------------------------------------------------------------------
    @Override
    public List<EventoBitacoraResponse> obtenerBitacoraReciente(){
        return List.copyOf(bitacora);
    }

    private void registrarEvento(Long pedidoId, EstadoPedido anterior, EstadoPedido nuevo, String cliente) {
        EventoBitacoraResponse evento = new EventoBitacoraResponse(
                LocalDateTime.now(), pedidoId, anterior, nuevo, cliente);
        if (bitacora.size() == LIMITE_BITACORA) {
            bitacora.removeLast();
        }
        bitacora.addFirst(evento);
    }
}
