package com.mecapro.mes.production.domain.exception;

public class OrderFrozenException extends RouteFrozenException {

    public OrderFrozenException(String message) {
        super(message);
    }
}
