package com.example.rest.webserv.restfulwebservice.social;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rest.webserv.restfulwebservice.common.ApiException;
import com.example.rest.webserv.restfulwebservice.common.CurrentUser;
import com.example.rest.webserv.restfulwebservice.post.Post;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.PostResponse;
import com.example.rest.webserv.restfulwebservice.post.PostRepository;
import com.example.rest.webserv.restfulwebservice.post.PostService.PostEvent;
import com.example.rest.webserv.restfulwebservice.social.SocialEntities.Bookmark;
import com.example.rest.webserv.restfulwebservice.social.SocialEntities.Follow;
import com.example.rest.webserv.restfulwebservice.social.SocialEntities.Notification;
import com.example.rest.webserv.restfulwebservice.user.User;
import com.example.rest.webserv.restfulwebservice.user.UserRepository;

@Service
@Transactional(readOnly = true)
public class SocialService {

    interface FollowRepository extends JpaRepository<Follow, Long> {
        boolean existsByFollowerIdAndFolloweeId(Long followerId, Long followeeId);

        @Modifying
        @Query("delete from Follow f where f.followerId = :a and f.followeeId = :b")
        int unfollow(@Param("a") Long followerId, @Param("b") Long followeeId);

        long countByFolloweeId(Long id);

        long countByFollowerId(Long id);

        @Query("select u from User u, Follow f where f.followeeId = :id and u.id = f.followerId and u.deleted = false order by f.createdAt desc")
        List<User> followers(@Param("id") Long id, PageRequest page);

        @Query("select u from User u, Follow f where f.followerId = :id and u.id = f.followeeId and u.deleted = false order by f.createdAt desc")
        List<User> following(@Param("id") Long id, PageRequest page);
    }

    interface BookmarkRepository extends JpaRepository<Bookmark, Long> {
        boolean existsByUserIdAndPostId(Long userId, Long postId);

        @Modifying
        @Query("delete from Bookmark b where b.userId = :u and b.postId = :p")
        int remove(@Param("u") Long userId, @Param("p") Long postId);

        @Modifying
        @Query("delete from Bookmark b where b.postId = :p")
        void removeForPost(@Param("p") Long postId);

        @Query("select b.postId from Bookmark b where b.userId = :u order by b.createdAt desc")
        List<Long> postIds(@Param("u") Long userId, PageRequest page);
    }

    interface NotificationRepository extends JpaRepository<Notification, Long> {
        List<Notification> findByRecipientIdOrderByCreatedAtDesc(Long recipientId, Limit limit);

        long countByRecipientIdAndReadAtIsNull(Long recipientId);

        @Modifying
        @Query("update Notification n set n.readAt = :now where n.recipientId = :r and n.readAt is null")
        int markAllRead(@Param("r") Long recipientId, @Param("now") Instant now);

        @Modifying
        @Query("delete from Notification n where n.postId = :p")
        void removeForPost(@Param("p") Long postId);
    }

    /** Posts by followed authors, newest first, keyset (cursor) paging. */
    interface FeedRepository extends JpaRepository<Post, Long> {
        @EntityGraph(attributePaths = "author")
        @Query("""
            select p from Post p
            where p.author.deleted = false
              and p.author.id in (select f.followeeId from Follow f where f.followerId = :me)
            order by p.createdAt desc, p.id desc""")
        List<Post> firstPage(@Param("me") Long me, Limit limit);

        @EntityGraph(attributePaths = "author")
        @Query("""
            select p from Post p
            where p.author.deleted = false
              and p.author.id in (select f.followeeId from Follow f where f.followerId = :me)
              and (p.createdAt < :ts or (p.createdAt = :ts and p.id < :id))
            order by p.createdAt desc, p.id desc""")
        List<Post> after(@Param("me") Long me, @Param("ts") Instant ts, @Param("id") Long id, Limit limit);
    }

    public record UserSummary(Long id, String name) {
        static UserSummary from(User u) {
            return new UserSummary(u.getId(), u.getName());
        }
    }

    public record FollowStats(Long userId, long followers, long following, boolean followedByMe) {
    }

    public record FeedPage(List<PostResponse> items, String nextCursor) {
    }

    public record NotificationView(Long id, String type, UserSummary actor, Long postId, Instant createdAt,
                                   boolean read) {
    }

    private final FollowRepository follows;
    private final BookmarkRepository bookmarks;
    private final NotificationRepository notifications;
    private final FeedRepository feed;
    private final UserRepository users;
    private final PostRepository posts;

    SocialService(FollowRepository follows, BookmarkRepository bookmarks, NotificationRepository notifications,
                  FeedRepository feed, UserRepository users, PostRepository posts) {
        this.follows = follows;
        this.bookmarks = bookmarks;
        this.notifications = notifications;
        this.feed = feed;
        this.users = users;
        this.posts = posts;
    }

    // ------------------------------------------------------------------ follows

    @Transactional
    public FollowStats follow(Long userId) {
        Long me = CurrentUser.id();
        if (me.equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot follow yourself");
        }
        requireUser(userId);
        if (!follows.existsByFollowerIdAndFolloweeId(me, userId)) {
            follows.save(new Follow(me, userId));
            notifications.save(new Notification(userId, "FOLLOW", me, null));
        }
        return stats(userId);
    }

    @Transactional
    public FollowStats unfollow(Long userId) {
        follows.unfollow(CurrentUser.id(), userId);
        return stats(userId);
    }

    public FollowStats stats(Long userId) {
        requireUser(userId);
        boolean mine = CurrentUser.jwtOrNull() != null
            && follows.existsByFollowerIdAndFolloweeId(CurrentUser.id(), userId);
        return new FollowStats(userId, follows.countByFolloweeId(userId), follows.countByFollowerId(userId), mine);
    }

    public List<UserSummary> followers(Long userId, int page) {
        return follows.followers(userId, PageRequest.of(page, 50)).stream().map(UserSummary::from).toList();
    }

    public List<UserSummary> following(Long userId, int page) {
        return follows.following(userId, PageRequest.of(page, 50)).stream().map(UserSummary::from).toList();
    }

    // ------------------------------------------------------------------ feed

    /**
     * Home feed with an opaque cursor. Keyset paging stays fast and does not skip or repeat
     * posts when new ones arrive (unlike offset paging).
     */
    public FeedPage feed(String cursor, int size) {
        int n = Math.min(Math.max(size, 1), 50);
        Instant ts = null;
        Long id = null;
        if (cursor != null && !cursor.isBlank()) {
            try {
                String[] parts = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8).split(":");
                ts = Instant.ofEpochSecond(Long.parseLong(parts[0]), Long.parseLong(parts[1]));
                id = Long.valueOf(parts[2]);
            } catch (RuntimeException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid cursor");
            }
        }
        List<Post> rows = ts == null ? feed.firstPage(CurrentUser.id(), Limit.of(n + 1))
            : feed.after(CurrentUser.id(), ts, id, Limit.of(n + 1));
        boolean more = rows.size() > n;
        List<Post> page = more ? rows.subList(0, n) : rows;
        String next = null;
        if (more) {
            Post last = page.get(page.size() - 1);
            next = Base64.getUrlEncoder().withoutPadding().encodeToString((last.getCreatedAt().getEpochSecond() + ":"
                + last.getCreatedAt().getNano() + ":" + last.getId()).getBytes(StandardCharsets.UTF_8));
        }
        return new FeedPage(page.stream().map(PostResponse::of).toList(), next);
    }

    // ------------------------------------------------------------------ bookmarks

    @Transactional
    public boolean bookmark(Long postId) {
        posts.findById(postId).orElseThrow(() -> ApiException.notFound("Post", postId));
        if (!bookmarks.existsByUserIdAndPostId(CurrentUser.id(), postId)) {
            bookmarks.save(new Bookmark(CurrentUser.id(), postId));
        }
        return true;
    }

    @Transactional
    public boolean unbookmark(Long postId) {
        bookmarks.remove(CurrentUser.id(), postId);
        return false;
    }

    public List<PostResponse> myBookmarks(int page) {
        List<Long> ids = bookmarks.postIds(CurrentUser.id(), PageRequest.of(page, 50));
        var byId = posts.findAllById(ids).stream()
            .filter(p -> !p.getAuthor().isDeleted())
            .collect(java.util.stream.Collectors.toMap(Post::getId, p -> p));
        return ids.stream().filter(byId::containsKey).map(i -> PostResponse.of(byId.get(i))).toList();
    }

    // ------------------------------------------------------------------ notifications

    public List<NotificationView> myNotifications() {
        Long me = CurrentUser.id();
        List<Notification> list = notifications.findByRecipientIdOrderByCreatedAtDesc(me, Limit.of(100));
        var actors = users.findAllById(list.stream().map(n -> n.actorId).distinct().toList()).stream()
            .collect(java.util.stream.Collectors.toMap(User::getId, UserSummary::from));
        return list.stream().map(n -> new NotificationView(n.id, n.type, actors.get(n.actorId), n.postId, n.createdAt,
            n.readAt != null)).toList();
    }

    public long unreadCount() {
        return notifications.countByRecipientIdAndReadAtIsNull(CurrentUser.id());
    }

    @Transactional
    public int markAllRead() {
        return notifications.markAllRead(CurrentUser.id(), Instant.now());
    }

    /** Turns post activity into notifications for the post author; cleans up when a post is deleted. */
    @EventListener
    @Transactional
    public void onPostEvent(PostEvent e) {
        switch (e.type()) {
            case "POST_LIKED", "COMMENT_ADDED" -> posts.findById(e.postId()).ifPresent(p -> {
                Long author = p.getAuthor().getId();
                if (!author.equals(e.actorId())) {
                    notifications.save(new Notification(author,
                        e.type().equals("POST_LIKED") ? "LIKE" : "COMMENT", e.actorId(), e.postId()));
                }
            });
            case "POST_DELETING" -> {
                bookmarks.removeForPost(e.postId());
                notifications.removeForPost(e.postId());
            }
            default -> {
            }
        }
    }

    private void requireUser(Long id) {
        users.findByIdAndDeletedFalse(id).orElseThrow(() -> ApiException.notFound("User", id));
    }
}
