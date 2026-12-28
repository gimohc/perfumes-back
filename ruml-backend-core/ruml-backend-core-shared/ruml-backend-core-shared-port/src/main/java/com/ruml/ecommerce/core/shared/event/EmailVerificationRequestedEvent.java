package com.ruml.ecommerce.core.shared.event;

public record EmailVerificationRequestedEvent(
        String email,
        String name,
        String verificationToken,
        int expiresHours,
        String locale,
        String welcomePromoCode
) implements LocalizedEmailEvent {

    public EmailVerificationRequestedEvent(
            String email,
            String name,
            String verificationToken,
            int expiresHours,
            String locale) {
        this(email, name, verificationToken, expiresHours, locale, null);
    }

    @Override
    public EmailVerificationRequestedEvent withLocale(String locale) {
        return new EmailVerificationRequestedEvent(
                email, name, verificationToken, expiresHours, locale, welcomePromoCode);
    }

    @Override
    public String toString() {
        return "EmailVerificationRequestedEvent[email=<redacted>, expiresHours=" + expiresHours
                + ", verificationToken=<REDACTED>, locale=" + locale
                + ", hasWelcomePromo=" + (welcomePromoCode != null && !welcomePromoCode.isBlank()) + "]";
    }
}
