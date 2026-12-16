package com.proyecto.repaso.pedidos_y_colas_de_despacho.exceptions;

public class PedidoNoEncontradoException extends RuntimeException{
    public PedidoNoEncontradoException(String message) {
        super(message);
    }
}
