package com.example.rest.webserv.restfulwebservice.demo;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.tags.Tag;

/** Original learning endpoints, kept and modernized. */
@RestController
@Tag(name = "Demo: hello and i18n")
public class HelloController {

    public record HelloBean(String message) {
    }

    private final MessageSource messages;

    HelloController(MessageSource messages) {
        this.messages = messages;
    }

    @GetMapping("/hello")
    public String hello() {
        return "Hello";
    }

    @GetMapping("/hello-bean")
    public HelloBean helloBean() {
        return new HelloBean("Hello");
    }

    @GetMapping("/hello/path-variable/{name}")
    public HelloBean helloPath(@PathVariable String name) {
        return new HelloBean("Hello, " + name);
    }

    /** Send Accept-Language: fr, ja or hi to get a translated greeting. */
    @GetMapping("/hello-int")
    public String helloInternational() {
        return messages.getMessage("good.morning.message", null, LocaleContextHolder.getLocale());
    }
}
