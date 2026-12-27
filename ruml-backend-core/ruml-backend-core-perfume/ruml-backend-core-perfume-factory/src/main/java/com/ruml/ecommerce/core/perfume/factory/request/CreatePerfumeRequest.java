package com.ruml.ecommerce.core.perfume.factory.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreatePerfumeRequest(
    @NotBlank(message = "Name is required")
    @Size(max = 200, message = "Name must not exceed 200 characters")
    String name,

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.01", message = "Price must be greater than zero")
    BigDecimal price,

    @NotBlank(message = "Top notes are required")
    @Size(max = 500, message = "Top notes must not exceed 500 characters")
    String topNotes,

    @NotBlank(message = "Heart notes are required")
    @Size(max = 500, message = "Heart notes must not exceed 500 characters")
    String heartNotes,

    @NotBlank(message = "Base notes are required")
    @Size(max = 500, message = "Base notes must not exceed 500 characters")
    String baseNotes,

    @Min(value = 1, message = "Volume must be at least 1 mL")
    @Max(value = 10000, message = "Volume must not exceed 10000 mL")
    int volumeMilliliters,

    @NotBlank(message = "Concentration is required")
    @Size(max = 100, message = "Concentration must not exceed 100 characters")
    String concentration,

    @Min(value = 0, message = "Initial stock must not be negative")
    @Max(value = 1000000, message = "Initial stock must not exceed 1000000")
    int initialStock
) {}
