package com.ruml.ecommerce.core.b2b.entity;

import com.ruml.ecommerce.core.shared.identity.Identity;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record B2BQuoteId(@Column(name = "id") String value) implements Identity<String>, Serializable {}
