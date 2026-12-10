package com.example.rest.webserv.restfulwebservice;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ApiIntegrationTests {

    @Autowired
    MockMvc mvc;

    private String register(String name, String email) throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"%s","email":"%s","password":"secret-pass-1","birthDate":"1990-01-01"}""".formatted(name, email)))
            .andExpect(status().isCreated());
        return token(email, "secret-pass-1");
    }

    private String token(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/token").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"%s"}""".formatted(email, password)))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return "Bearer " + extract(body, "accessToken");
    }

    private static String extract(String json, String field) {
        Matcher m = Pattern.compile("\"" + field + "\"\\s*:\\s*\"?([^\",}]+)").matcher(json);
        if (!m.find()) {
            throw new AssertionError(field + " not found in " + json);
        }
        return m.group(1);
    }

    private static String uniqueEmail() {
        return "u" + UUID.randomUUID().toString().substring(0, 8) + "@test.com";
    }

    @Test
    void contextLoadsAndDemoEndpointsWork() throws Exception {
        mvc.perform(get("/hello")).andExpect(status().isOk());
        mvc.perform(get("/hello-int").header("Accept-Language", "fr"))
            .andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string("Bonjour"));
        mvc.perform(get("/filtering").param("fields", "field3"))
            .andExpect(jsonPath("$.field3").value("value3"))
            .andExpect(jsonPath("$.field1").doesNotExist());
        mvc.perform(get("/person/header").header("X-API-VERSION", "2"))
            .andExpect(jsonPath("$.name.firstName").value("Bob"));
    }

    @Test
    void seededPostsArePublicAndPaged() throws Exception {
        mvc.perform(get("/api/v1/posts").param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.size").value(2))
            .andExpect(jsonPath("$.totalElements").value(greaterThanOrEqualTo(3)));
        mvc.perform(get("/api/v1/posts").param("tag", "java"))
            .andExpect(jsonPath("$.totalElements").value(greaterThanOrEqualTo(2)));
    }

    @Test
    void writeRequiresToken() throws Exception {
        mvc.perform(post("/api/v1/posts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"x\",\"content\":\"y\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordGives401ProblemDetail() throws Exception {
        mvc.perform(post("/api/v1/auth/token").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@example.com\",\"password\":\"nope-nope\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.title").value("Unauthorized"));
    }

    @Test
    void validationErrorsAreProblemDetails() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"A\",\"email\":\"bad\",\"password\":\"short\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(header().string("Content-Type", containsString("application/problem+json")))
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.email").exists())
            .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void duplicateEmailIsConflict() throws Exception {
        String email = uniqueEmail();
        register("Dup User", email);
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Dup","email":"%s","password":"secret-pass-1"}""".formatted(email)))
            .andExpect(status().isConflict());
    }

    @Test
    void fullPostLifecycleWithCommentsLikesAndOwnership() throws Exception {
        String alice = register("Alice", uniqueEmail());
        String bob = register("Bob", uniqueEmail());

        String created = mvc.perform(post("/api/v1/posts").header("Authorization", alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Hello\",\"content\":\"World\",\"tags\":[\"Intro\",\" news \"]}"))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andExpect(jsonPath("$.tags.length()").value(2))
            .andReturn().getResponse().getContentAsString();
        String postId = extract(created, "id");

        // HATEOAS links
        mvc.perform(get("/api/v1/posts/" + postId))
            .andExpect(jsonPath("$._links.self.href").exists())
            .andExpect(jsonPath("$._links.author.href").exists());

        // Bob cannot edit Alice's post
        mvc.perform(put("/api/v1/posts/" + postId).header("Authorization", bob)
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Hacked\",\"content\":\"x\"}"))
            .andExpect(status().isForbidden());

        // Likes are idempotent
        mvc.perform(put("/api/v1/posts/" + postId + "/like").header("Authorization", bob))
            .andExpect(jsonPath("$.likeCount").value(1));
        mvc.perform(put("/api/v1/posts/" + postId + "/like").header("Authorization", bob))
            .andExpect(jsonPath("$.likeCount").value(1));

        // Comments
        mvc.perform(post("/api/v1/posts/" + postId + "/comments").header("Authorization", bob)
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Nice post\"}"))
            .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/posts/" + postId + "/comments"))
            .andExpect(jsonPath("$.content[0].text").value("Nice post"));
        mvc.perform(get("/api/v1/posts/" + postId))
            .andExpect(jsonPath("$.commentCount").value(1))
            .andExpect(jsonPath("$.likeCount").value(1));

        // Owner deletes; then 404 as a problem detail
        mvc.perform(delete("/api/v1/posts/" + postId).header("Authorization", alice))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/posts/" + postId))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.detail").value(containsString("Post not found")));
    }

    @Test
    void etagReturns304WhenUnchanged() throws Exception {
        String etag = mvc.perform(get("/api/v1/users"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getHeader("ETag");
        mvc.perform(get("/api/v1/users").header("If-None-Match", etag))
            .andExpect(status().isNotModified());
    }

    @Test
    void onlyAdminCanChangeRoles() throws Exception {
        String user = register("Normal", uniqueEmail());
        mvc.perform(put("/api/v1/users/1/role").param("role", "ADMIN").header("Authorization", user))
            .andExpect(status().isForbidden());
        String admin = token("admin@example.com", "admin12345");
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/metrics").header("Authorization", admin)).andExpect(status().isOk());
    }

    @Test
    void openApiDocsArePublished() throws Exception {
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.info.title").value("Social REST API"));
    }
}
