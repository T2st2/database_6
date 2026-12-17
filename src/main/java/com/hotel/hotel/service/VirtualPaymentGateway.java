package com.hotel.hotel.service;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/** 가상 승인기. 테스트에서 거절 응답을 주입할 수 있다. */
@Component
public class VirtualPaymentGateway {
    public boolean approve(BigDecimal amount, String method) {
        return true;
    }
}
