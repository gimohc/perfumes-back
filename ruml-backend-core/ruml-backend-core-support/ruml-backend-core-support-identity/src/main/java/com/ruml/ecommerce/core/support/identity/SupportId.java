package com.ruml.ecommerce.core.support.identity;

import com.ruml.ecommerce.core.shared.identity.Identity;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record SupportId(@Column(name = "id") String value) implements Identity<String>, Serializable {
}
