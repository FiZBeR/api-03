package com.proyecto.repaso.pedidos_y_colas_de_despacho.dtos;

import java.time.LocalDateTime;

public record ErrorResponse(
        int status,
        String error,
        String mensaje,
        LocalDateTime timestamp
) {

}
