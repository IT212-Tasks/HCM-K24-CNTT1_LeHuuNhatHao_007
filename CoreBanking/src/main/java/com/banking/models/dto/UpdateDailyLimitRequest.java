package com.banking.models.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateDailyLimitRequest {

    @NotNull(message = "Hạn mức mới không được để trống")
    @DecimalMin(value = "0.0000", message = "Hạn mức phải lớn hơn hoặc bằng 0")
    private BigDecimal dailyLimit;
}
