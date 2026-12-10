package com.example.rest.webserv.restfulwebservice.social;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.rest.webserv.restfulwebservice.post.PostDtos.PostResponse;
import com.example.rest.webserv.restfulwebservice.social.SocialService.FeedPage;
import com.example.rest.webserv.restfulwebservice.social.SocialService.FollowStats;
import com.example.rest.webserv.restfulwebservice.social.SocialService.NotificationView;
import com.example.rest.webserv.restfulwebservice.social.SocialService.UserSummary;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Social", description = "Follows, home feed, bookmarks and notifications")
public class SocialController {

    private final SocialService service;

    SocialController(SocialService service) {
        this.service = service;
    }

    @PutMapping("/users/{id}/follow")
    @Operation(summary = "Follow a user (idempotent)")
    public FollowStats follow(@PathVariable Long id) {
        return service.follow(id);
    }

    @DeleteMapping("/users/{id}/follow")
    @Operation(summary = "Unfollow a user (idempotent)")
    public FollowStats unfollow(@PathVariable Long id) {
        return service.unfollow(id);
    }

    @GetMapping("/users/{id}/follow-stats")
    public FollowStats stats(@PathVariable Long id) {
        return service.stats(id);
    }

    @GetMapping("/users/{id}/followers")
    public List<UserSummary> followers(@PathVariable Long id, @RequestParam(defaultValue = "0") int page) {
        return service.followers(id, page);
    }

    @GetMapping("/users/{id}/following")
    public List<UserSummary> following(@PathVariable Long id, @RequestParam(defaultValue = "0") int page) {
        return service.following(id, page);
    }

    @GetMapping("/feed")
    @Operation(summary = "Home feed: posts by people you follow. Pass nextCursor back as cursor for the next page.")
    public FeedPage feed(@RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size) {
        return service.feed(cursor, size);
    }

    @PutMapping("/posts/{id}/bookmark")
    @Operation(summary = "Save a post (idempotent)")
    public Map<String, Object> bookmark(@PathVariable Long id) {
        return Map.of("postId", id, "bookmarked", service.bookmark(id));
    }

    @DeleteMapping("/posts/{id}/bookmark")
    public Map<String, Object> unbookmark(@PathVariable Long id) {
        return Map.of("postId", id, "bookmarked", service.unbookmark(id));
    }

    @GetMapping("/me/bookmarks")
    @Operation(summary = "Your saved posts, newest first")
    public List<PostResponse> bookmarks(@RequestParam(defaultValue = "0") int page) {
        return service.myBookmarks(page);
    }

    @GetMapping("/me/notifications")
    @Operation(summary = "Likes, comments and follows on your content (latest 100)")
    public Map<String, Object> notifications() {
        List<NotificationView> list = service.myNotifications();
        return Map.of("unread", service.unreadCount(), "items", list);
    }

    @PostMapping("/me/notifications/read-all")
    public Map<String, Object> readAll() {
        return Map.of("marked", service.markAllRead());
    }
}
