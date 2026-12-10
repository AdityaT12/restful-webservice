package com.example.rest.webserv.restfulwebservice.config;

import java.util.List;
import java.util.Locale;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.ShallowEtagHeaderFilter;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class WebConfig {

    /** i18n: pick the language from the Accept-Language header (en, fr, ja, hi). */
    @Bean
    LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        resolver.setDefaultLocale(Locale.US);
        resolver.setSupportedLocales(List.of(Locale.US, Locale.FRENCH, Locale.JAPANESE, Locale.forLanguageTag("hi")));
        return resolver;
    }

    /** ETag + If-None-Match support: unchanged GET responses return 304 and save bandwidth. */
    @Bean
    FilterRegistrationBean<ShallowEtagHeaderFilter> etagFilter() {
        FilterRegistrationBean<ShallowEtagHeaderFilter> bean = new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
        bean.addUrlPatterns("/api/*");
        return bean;
    }

    @Bean
    FilterRegistrationBean<RateLimitFilter> rateLimitFilter(AppProperties props) {
        FilterRegistrationBean<RateLimitFilter> bean = new FilterRegistrationBean<>(new RateLimitFilter(props.rateLimit()));
        bean.addUrlPatterns("/api/*");
        bean.setOrder(Integer.MIN_VALUE + 10);
        return bean;
    }

    /** Runs after authentication (Spring Security's filter chain), so the key is scoped to the caller. */
    @Bean
    FilterRegistrationBean<IdempotencyFilter> idempotencyFilter() {
        FilterRegistrationBean<IdempotencyFilter> bean = new FilterRegistrationBean<>(new IdempotencyFilter());
        bean.addUrlPatterns("/api/*");
        bean.setOrder(Integer.MAX_VALUE - 10);
        return bean;
    }

    @Bean
    OpenAPI openApi() {
        String scheme = "bearerAuth";
        return new OpenAPI()
            .info(new Info()
                .title("Social REST API")
                .version("2.1.0")
                .description("Users, posts, comments, likes, follows, feed, bookmarks and notifications. POST accepts an Idempotency-Key header. Get a token from POST /api/v1/auth/token, then click Authorize.")
                .contact(new Contact().name("Aditya Tripathi").url("https://www.linkedin.com/in/aditya12t"))
                .license(new License().name("MIT").url("https://opensource.org/license/mit")))
            .components(new Components().addSecuritySchemes(scheme,
                new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
            .addSecurityItem(new SecurityRequirement().addList(scheme));
    }
}
