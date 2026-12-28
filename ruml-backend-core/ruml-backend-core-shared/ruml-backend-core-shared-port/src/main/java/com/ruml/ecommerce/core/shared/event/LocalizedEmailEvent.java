package com.ruml.ecommerce.core.shared.event;

/**
 * Marker interface for transactional email events whose locale can be captured
 * on the originating request thread before asynchronous dispatch after commit.
 */
public interface LocalizedEmailEvent {
    String locale();
    Object withLocale(String locale);
}
