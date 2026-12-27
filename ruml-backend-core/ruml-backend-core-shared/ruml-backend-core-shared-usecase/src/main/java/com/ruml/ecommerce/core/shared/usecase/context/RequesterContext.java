package com.ruml.ecommerce.core.shared.usecase.context;

import java.util.Locale;
import java.util.Set;

public record RequesterContext(String userId, Set<String> roles, Locale locale) {

    public boolean isAdmin() {
        return roles != null && (roles.contains("ROLE_ADMIN") || roles.contains("ROLE_SUPER_ADMIN"));
    }
}
