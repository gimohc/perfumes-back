package com.ruml.ecommerce.core.payment.entity;

import com.ruml.ecommerce.core.shared.identity.Identity;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record PaymentIntentId(@Column(name = "id") String value) implements Identity<String>, Serializable {}
