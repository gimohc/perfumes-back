package com.ruml.ecommerce.presentation.spring.email;

import com.ruml.ecommerce.core.shared.event.LocalizedEmailEvent;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import java.util.Locale;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

@Component
public class SpringEventPublisherAdapter implements EventPublisherPort {

    private final ApplicationEventPublisher delegate;

    public SpringEventPublisherAdapter(ApplicationEventPublisher delegate) {
        this.delegate = delegate;
    }

    @Override
    public void publish(Object event) {
        if (event == null) {
            return;
        }
        Object enriched = event;
        if (event instanceof LocalizedEmailEvent localized
                && (localized.locale() == null || localized.locale().isBlank())) {
            enriched = localized.withLocale(resolveRequestLocale());
        }
        delegate.publishEvent(enriched);
    }

    private static String resolveRequestLocale() {
        Locale locale = LocaleContextHolder.getLocale();
        return (locale != null && "ar".equalsIgnoreCase(locale.getLanguage())) ? "ar" : "en";
    }
}
