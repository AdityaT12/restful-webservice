package com.example.rest.webserv.restfulwebservice;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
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

@SpringBootTest(properties = "app.rate-limit.enabled=false")
@AutoConfigureMockMvc
class SocialAndIdempotencyTests {

    @Autowired
    MockMvc mvc;

    private record Account(Long id, String token) {
    }

    private Account newUser(String name) throws Exception {
        String email = "s" + UUID.randomUUID().toString().substring(0, 8) + "@test.com";
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"secret-pass-1\"}"))
            .andExpect(status().isCreated());
        String body = mvc.perform(post("/api/v1/auth/token").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"secret-pass-1\"}"))
            .andReturn().getResponse().getContentAsString();
        return new Account(Long.valueOf(find(body, "userId")), "Bearer " + find(body, "accessToken"));
    }

    private static String find(String json, String field) {
        Matcher m = Pattern.compile("\"" + field + "\"\\s*:\\s*\"?([^\",}]+)").matcher(json);
        if (!m.find()) {
            throw new AssertionError(field + " not in " + json);
        }
        return m.group(1);
    }

    private String createPost(Account a, String title) throws Exception {
        String body = mvc.perform(post("/api/v1/posts").header("Authorization", a.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"" + title + "\",\"content\":\"text\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return find(body, "id");
    }

    @Test
    void followFeedWithCursorAndNotifications() throws Exception {
        Account author = newUser("Author");
        Account reader = newUser("Reader");
        for (int i = 1; i <= 3; i++) {
            createPost(author, "Post " + i);
        }
        mvc.perform(put("/api/v1/users/" + author.id() + "/follow").header("Authorization", reader.token()))
            .andExpect(jsonPath("$.followers").value(1));
        mvc.perform(put("/api/v1/users/" + author.id() + "/follow").header("Authorization", reader.token()))
            .andExpect(jsonPath("$.followers").value(1)); // idempotent

        String page1 = mvc.perform(get("/api/v1/feed").param("size", "2").header("Authorization", reader.token()))
            .andExpect(jsonPath("$.items", hasSize(2)))
            .andExpect(jsonPath("$.items[0].title").value("Post 3"))
            .andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/v1/feed").param("size", "2").param("cursor", find(page1, "nextCursor"))
                .header("Authorization", reader.token()))
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].title").value("Post 1"))
            .andExpect(jsonPath("$.nextCursor").doesNotExist());

        mvc.perform(get("/api/v1/me/notifications").header("Authorization", author.token()))
            .andExpect(jsonPath("$.unread").value(1))
            .andExpect(jsonPath("$.items[0].type").value("FOLLOW"))
            .andExpect(jsonPath("$.items[0].actor.name").value("Reader"));
    }

    @Test
    void bookmarksAndLikeNotificationsAreCleanedWhenPostIsDeleted() throws Exception {
        Account author = newUser("Writer");
        Account fan = newUser("Fan");
        String postId = createPost(author, "Keep me");
        mvc.perform(put("/api/v1/posts/" + postId + "/bookmark").header("Authorization", fan.token()))
            .andExpect(jsonPath("$.bookmarked").value(true));
        mvc.perform(put("/api/v1/posts/" + postId + "/like").header("Authorization", fan.token()));
        mvc.perform(get("/api/v1/me/bookmarks").header("Authorization", fan.token()))
            .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/v1/me/notifications").header("Authorization", author.token()))
            .andExpect(jsonPath("$.items[0].type").value("LIKE"));
        mvc.perform(delete("/api/v1/posts/" + postId).header("Authorization", author.token()))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/me/bookmarks").header("Authorization", fan.token()))
            .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void idempotencyKeyReplaysAndRejectsMismatch() throws Exception {
        Account a = newUser("Retry");
        String key = UUID.randomUUID().toString();
        String body = "{\"title\":\"Once\",\"content\":\"only once\"}";
        String first = mvc.perform(post("/api/v1/posts").header("Authorization", a.token())
                .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String second = mvc.perform(post("/api/v1/posts").header("Authorization", a.token())
                .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andExpect(header().string("Idempotent-Replayed", "true"))
            .andReturn().getResponse().getContentAsString();
        assertEquals(find(first, "id"), find(second, "id"));
        mvc.perform(get("/api/v1/posts").param("authorId", String.valueOf(a.id())))
            .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(post("/api/v1/posts").header("Authorization", a.token())
                .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Different\",\"content\":\"x\"}"))
            .andExpect(status().isUnprocessableContent());
    }
}
