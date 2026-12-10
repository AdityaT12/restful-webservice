package com.example.rest.webserv.restfulwebservice.demo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.tags.Tag;

/** The four classic API versioning styles: URI, request param, header, and media type. */
@RestController
@Tag(name = "Demo: API versioning")
public class PersonVersioningController {

    public record Name(String firstName, String lastName) {
    }

    public record PersonV1(String name) {
    }

    public record PersonV2(Name name) {
    }

    private static final PersonV1 V1 = new PersonV1("Bob Charlie");
    private static final PersonV2 V2 = new PersonV2(new Name("Bob", "Charlie"));

    @GetMapping("/v1/person")
    public PersonV1 uriV1() { return V1; }

    @GetMapping("/v2/person")
    public PersonV2 uriV2() { return V2; }

    @GetMapping(value = "/person/param", params = "version=1")
    public PersonV1 paramV1() { return V1; }

    @GetMapping(value = "/person/param", params = "version=2")
    public PersonV2 paramV2() { return V2; }

    @GetMapping(value = "/person/header", headers = "X-API-VERSION=1")
    public PersonV1 headerV1() { return V1; }

    @GetMapping(value = "/person/header", headers = "X-API-VERSION=2")
    public PersonV2 headerV2() { return V2; }

    @GetMapping(value = "/person/produces", produces = "application/vnd.company.app-v1+json")
    public PersonV1 producesV1() { return V1; }

    @GetMapping(value = "/person/produces", produces = "application/vnd.company.app-v2+json")
    public PersonV2 producesV2() { return V2; }
}
