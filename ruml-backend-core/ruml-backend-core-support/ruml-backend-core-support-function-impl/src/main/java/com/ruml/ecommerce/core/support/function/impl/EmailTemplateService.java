package com.ruml.ecommerce.core.support.function.impl;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

@Component
public class EmailTemplateService {

    private static final String TEMPLATE_PREFIX = "templates/email/";
    private final SpringTemplateEngine htmlEngine;
    private final SpringTemplateEngine textEngine;

    public EmailTemplateService() {
        ClassLoaderTemplateResolver htmlResolver = new ClassLoaderTemplateResolver();
        htmlResolver.setPrefix(TEMPLATE_PREFIX);
        htmlResolver.setSuffix(".html");
        htmlResolver.setTemplateMode(TemplateMode.HTML);
        htmlResolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        htmlResolver.setCacheable(true);

        ClassLoaderTemplateResolver textResolver = new ClassLoaderTemplateResolver();
        textResolver.setPrefix(TEMPLATE_PREFIX);
        textResolver.setSuffix(".txt");
        textResolver.setTemplateMode(TemplateMode.TEXT);
        textResolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        textResolver.setCacheable(true);

        this.htmlEngine = new SpringTemplateEngine();
        this.htmlEngine.setTemplateResolver(htmlResolver);

        this.textEngine = new SpringTemplateEngine();
        this.textEngine.setTemplateResolver(textResolver);
    }

    public RenderedEmail render(String baseName, String locale, Map<String, Object> variables) {
        String lang = normalizeLocale(locale);
        String templateKey = baseName + "_" + lang;
        Locale javaLocale = "ar".equals(lang) ? Locale.forLanguageTag("ar") : Locale.ENGLISH;
        Context context = new Context(javaLocale);
        if (variables != null) {
            context.setVariables(variables);
        }
        context.setVariable("lang", lang);
        context.setVariable("dir", "ar".equals(lang) ? "rtl" : "ltr");
        String html = htmlEngine.process(templateKey, context);
        String text = textEngine.process(templateKey, context);
        return new RenderedEmail(html, text, lang);
    }

    public static String normalizeLocale(String locale) {
        if (locale != null && locale.trim().toLowerCase(Locale.ROOT).startsWith("ar")) {
            return "ar";
        }
        return "en";
    }

    public record RenderedEmail(String html, String text, String locale) {}
}
