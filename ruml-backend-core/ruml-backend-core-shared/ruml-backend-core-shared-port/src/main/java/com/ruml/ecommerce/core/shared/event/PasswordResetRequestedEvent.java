package com.ruml.ecommerce.core.shared.event;

public record PasswordResetRequestedEvent(
        String email,
        String name,
        String resetToken,
        int expiresMinutes,
        String locale
) implements LocalizedEmailEvent {

    @Override
    public PasswordResetRequestedEvent withLocale(String locale) {
        return new PasswordResetRequestedEvent(email, name, resetToken, expiresMinutes, locale);
    }

    @Override
    public String toString() {
        return "PasswordResetRequestedEvent[email=<redacted>, expiresMinutes=" + expiresMinutes
                + ", resetToken=<REDACTED>, locale=" + locale + "]";
    }
}
