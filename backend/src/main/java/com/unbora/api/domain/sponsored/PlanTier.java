package com.unbora.api.domain.sponsored;

import java.math.BigDecimal;

public enum PlanTier {
    BRONZE(99),
    SILVER(179),
    GOLD(299),
    CUSTOM(199);

    private final double monthlyPrice;

    PlanTier(double monthlyPrice) {
        this.monthlyPrice = monthlyPrice;
    }

    /** O preco sai sempre daqui; so o plano CUSTOM aceita o valor combinado com o lojista. */
    public BigDecimal price(BigDecimal agreed) {
        return this == CUSTOM && agreed != null ? agreed : BigDecimal.valueOf(monthlyPrice);
    }
}
