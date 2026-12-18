package com.proyecto.repaso.pedidos_y_colas_de_despacho.models;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.exceptions.TransicionEstadoInvalidaException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "pedidos")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombreCliente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PrioridadPedido prioridad;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPedido estado;

    @Column(nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DetallePedido> detalles = new ArrayList<>();

    public Pedido(String nombreCliente, PrioridadPedido prioridad) {
        if (nombreCliente == null || nombreCliente.isBlank()) {
            throw new IllegalArgumentException("El nombre del cliente es obligatorio");
        }
        if (prioridad == null) {
            throw new IllegalArgumentException("La prioridad es obligatoria");
        }
        this.nombreCliente = nombreCliente.strip();
        this.prioridad = prioridad;
        this.estado = EstadoPedido.PENDIENTE;
        this.fechaCreacion = LocalDateTime.now();
        this.total = BigDecimal.ZERO;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Pedido pedido = (Pedido) o;
        return id != null && Objects.equals(id, pedido.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    public void agregarDetalle(DetallePedido nuevoDetalle) {
        if (nuevoDetalle == null) {
            throw new IllegalArgumentException("El detalle no puede ser nulo");
        }

        for (DetallePedido existente : this.detalles) {
            if (existente.getNombreProducto().equalsIgnoreCase(nuevoDetalle.getNombreProducto())) {
                if (existente.getPrecioUnitario().compareTo(nuevoDetalle.getPrecioUnitario()) != 0) {
                    throw new IllegalArgumentException("Los precios no coinciden para el producto: " + nuevoDetalle.getNombreProducto());
                }
                existente.sumarCantidad(nuevoDetalle.getCantidad());
                this.total = this.total.add(nuevoDetalle.subTotal());
                return;
            }
        }

        this.detalles.add(nuevoDetalle);
        nuevoDetalle.setPedido(this); // Conecta la FK en PostgreSQL
        this.total = this.total.add(nuevoDetalle.subTotal());
    }

    public void avanzarEstado() {
        switch(estado) {
            case PENDIENTE -> estado = EstadoPedido.EN_PREPARACION;
            case EN_PREPARACION -> estado = EstadoPedido.LISTO;
            case LISTO -> estado = EstadoPedido.ENTREGADO;
            case ENTREGADO -> throw new TransicionEstadoInvalidaException("El pedido ya fue entregado");
            case CANCELADO -> throw new TransicionEstadoInvalidaException("El pedido ya fue cancelado");
        }

    }


    public void cancelarPedido() {
        switch(estado) {
            case PENDIENTE -> estado = EstadoPedido.CANCELADO;
            case EN_PREPARACION -> estado = EstadoPedido.CANCELADO;
            case LISTO, ENTREGADO, CANCELADO -> throw new TransicionEstadoInvalidaException("El pedido No puede ser cancelado, su estado actual es: " + estado);
        }
    }

}
