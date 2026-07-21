package com.banking.models.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransferRequest {

    @NotBlank(message = "Tài khoản nguồn không được để trống")
    private String sourceAccountNumber;

    @NotBlank(message = "Tài khoản đích không được để trống")
    private String targetAccountNumber;

    @NotNull(message = "Số tiền chuyển không được để trống")
    @DecimalMin(value = "0.0001", message = "Số tiền chuyển phải lớn hơn 0")
    private BigDecimal amount;

    private String description;
}
