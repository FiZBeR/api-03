package com.proyecto.repaso.pedidos_y_colas_de_despacho.controllers;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.CrearPedidoRequest;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.EventoBitacoraResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.PedidoResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos.PedidoResumenResponse;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.services.PedidoServiceImple;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/pedidos")
@RequiredArgsConstructor
public class PedidoController {

    private final PedidoServiceImple pedidoServ;

    @PostMapping()
    public ResponseEntity<PedidoResponse> crearPedido(@Valid @RequestBody CrearPedidoRequest request){
        PedidoResponse pedidoResponse = pedidoServ.crearPedido(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(pedidoResponse);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PedidoResponse> obtenerPorId(@PathVariable Long id){
        PedidoResponse pedidoResponse = pedidoServ.obtenerPorId(id);
        return ResponseEntity.status(HttpStatusCode.valueOf(200)).body(pedidoResponse);
    }

    @GetMapping("?estado=PENDIENTE&page=0&size=10")
    public ResponseEntity<Page<PedidoResumenResponse>> listarPorEstado(@PathVariable EstadoPedido estado,
                                                                       @PageableDefault(size = 10, sort = "fechaCreacion", direction = Sort.Direction.DESC) Pageable pageable){
        Page<PedidoResumenResponse> pedidosPorEstado = pedidoServ.listarPorEstado(estado, pageable);
        return ResponseEntity.status(HttpStatusCode.valueOf(200)).body(pedidosPorEstado);
    }

    @GetMapping("/cola/siguiente")
    public ResponseEntity<PedidoResponse> siguienteEnCola(){
        Optional<PedidoResponse> pedidoResponse = pedidoServ.verSiguienteEnCola();
        return ResponseEntity.of(pedidoResponse);
    }

    @PostMapping("/cola/despachar")
    public ResponseEntity<PedidoResponse> despacharSiguiente(){
        Optional<PedidoResponse> pedidoResponse = pedidoServ.despacharSiguienteParaPreparacion();
        return ResponseEntity.of(pedidoResponse);
    }

    @PatchMapping("/{id}/avanzar")
    public ResponseEntity<PedidoResponse> avanzarEstado(@PathVariable Long id){
        PedidoResponse pedidoResponse = pedidoServ.avanzarEstado(id);
        return ResponseEntity.status(HttpStatusCode.valueOf(200)).body(pedidoResponse);
    }

    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<PedidoResponse> cancelarPedido(@PathVariable Long id){
        PedidoResponse pedidoResponse = pedidoServ.cancelarPedido(id);
        return ResponseEntity.status(HttpStatusCode.valueOf(200)).body(pedidoResponse);
    }

    @GetMapping("/bitacora")
    public ResponseEntity<List<EventoBitacoraResponse>> obtenerBitacora(){
        List<EventoBitacoraResponse> bitacoraResponse = pedidoServ.obtenerBitacoraReciente();
        return ResponseEntity.status(HttpStatusCode.valueOf(200)).body(bitacoraResponse);
    }

}
