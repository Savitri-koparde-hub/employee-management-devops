package ems;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;

public record Employee(
    Long id,
    @NotBlank @Size(max=100) String name,
    @Email @NotBlank @Size(max=180) String email,
    @NotBlank @Size(max=80) String department,
    @NotBlank @Size(max=80) String designation,
    @NotNull @PositiveOrZero @Digits(integer=10,fraction=2) BigDecimal salary
) {}
