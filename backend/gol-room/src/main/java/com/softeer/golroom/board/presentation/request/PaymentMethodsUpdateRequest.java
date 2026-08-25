package com.softeer.golroom.board.presentation.request;

import com.softeer.golroom.board.domain.PaymentMethod;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record PaymentMethodsUpdateRequest(
        @NotNull(message = "결제수단 목록을 보내 주세요.")
        Set<PaymentMethod> paymentMethods
) {
}
