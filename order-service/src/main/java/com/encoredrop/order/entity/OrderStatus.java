package com.encoredrop.order.entity;

public enum OrderStatus {
    PENDING,          
    AWAITING_PAYMENT,
    CONFIRMED,        
    PAYMENT_FAILED,   
    COMPENSATED       
}