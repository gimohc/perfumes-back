package com.ruml.ecommerce.core.support.factory.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitContactFormRequest(
    @NotBlank(message = "Sender email is required")
    @Email(message = "Sender email must be valid")
    @Size(max = 254, message = "Sender email must not exceed 254 characters")
    String senderEmail,

    @NotBlank(message = "Subject is required")
    @Size(max = 200, message = "Subject must not exceed 200 characters")
    String subject,

    @NotBlank(message = "Message body is required")
    @Size(max = 5000, message = "Message body must not exceed 5000 characters")
    String messageBody
) {}
