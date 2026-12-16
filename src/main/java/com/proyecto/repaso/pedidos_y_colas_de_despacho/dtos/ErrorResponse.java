package com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos;

import java.time.LocalDateTime;
import java.util.List;

public record ErrorResponse(
        LocalDateTime timestamp,
        int status, String error,
        String mensaje,
        List<String> detalles
) {
}
