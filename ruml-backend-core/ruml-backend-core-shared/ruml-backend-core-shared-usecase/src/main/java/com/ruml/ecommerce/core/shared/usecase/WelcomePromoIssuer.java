package com.ruml.ecommerce.core.shared.usecase;

import java.util.Optional;

public interface WelcomePromoIssuer {
    Optional<String> issueWelcomePromo(String email, String locale);
}
