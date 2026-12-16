package com.proyecto.repaso.pedidos_y_colas_de_despacho.exceptions;

public class TransicionEstadoInvalidaException extends RuntimeException{
    public TransicionEstadoInvalidaException(String message) {
        super(message);
    }
}
