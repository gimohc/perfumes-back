package com.ruml.ecommerce.core.shared.event;

public record EmailVerificationRequestedEvent(
        String email,
        String name,
        String verificationToken,
        int expiresHours,
        String locale
) implements LocalizedEmailEvent {

    @Override
    public EmailVerificationRequestedEvent withLocale(String locale) {
        return new EmailVerificationRequestedEvent(email, name, verificationToken, expiresHours, locale);
    }

    @Override
    public String toString() {
        return "EmailVerificationRequestedEvent[email=<redacted>, expiresHours=" + expiresHours
                + ", verificationToken=<REDACTED>, locale=" + locale + "]";
    }
}
