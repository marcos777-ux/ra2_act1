package com.marcos.aad.model;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record SaleDetail(
        Integer saleId,
        Integer productId,
        Integer quantity,
        BigDecimal unitPrice
) {}