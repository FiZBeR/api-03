package com.proyecto.repaso.pedidos_y_colas_de_despacho.repositories;

import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.EstadoPedido;
import com.proyecto.repaso.pedidos_y_colas_de_despacho.models.Pedido;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    @Query("SELECT p FROM Pedido p LEFT JOIN FETCH p.detalles WHERE p.id = :id")
    Optional<Pedido> findByIdConDetalles(@Param("id") Long id);

    @Query("SELECT DISTINCT p FROM Pedido p LEFT JOIN FETCH p.detalles WHERE p.estado = :estado")
    List<Pedido> findByEstadoConDetalles(@Param("estado")EstadoPedido estado);

    Page<Pedido> findByEstado(EstadoPedido estado, Pageable pageable);
}
