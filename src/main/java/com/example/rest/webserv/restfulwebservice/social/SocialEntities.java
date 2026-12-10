package com.example.rest.webserv.restfulwebservice.social;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Small social-graph entities: follows, bookmarks and in-app notifications. */
final class SocialEntities {

    private SocialEntities() {
    }

    @Entity(name = "Follow")
    @Table(name = "follow", uniqueConstraints = @UniqueConstraint(columnNames = {"follower_id", "followee_id"}),
        indexes = @Index(name = "idx_follow_followee", columnList = "followee_id"))
    static class Follow {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
        @Column(name = "follower_id", nullable = false) Long followerId;
        @Column(name = "followee_id", nullable = false) Long followeeId;
        @Column(nullable = false) Instant createdAt = Instant.now();

        protected Follow() {
        }

        Follow(Long followerId, Long followeeId) {
            this.followerId = followerId;
            this.followeeId = followeeId;
        }
    }

    @Entity(name = "Bookmark")
    @Table(name = "bookmark", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "post_id"}))
    static class Bookmark {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
        @Column(name = "user_id", nullable = false) Long userId;
        @Column(name = "post_id", nullable = false) Long postId;
        @Column(nullable = false) Instant createdAt = Instant.now();

        protected Bookmark() {
        }

        Bookmark(Long userId, Long postId) {
            this.userId = userId;
            this.postId = postId;
        }
    }

    @Entity(name = "Notification")
    @Table(name = "notification", indexes = @Index(name = "idx_notification_recipient", columnList = "recipient_id,read_at"))
    static class Notification {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
        @Column(name = "recipient_id", nullable = false) Long recipientId;
        @Column(nullable = false, length = 20) String type;
        @Column(name = "actor_id", nullable = false) Long actorId;
        @Column(name = "post_id") Long postId;
        @Column(nullable = false) Instant createdAt = Instant.now();
        @Column(name = "read_at") Instant readAt;

        protected Notification() {
        }

        Notification(Long recipientId, String type, Long actorId, Long postId) {
            this.recipientId = recipientId;
            this.type = type;
            this.actorId = actorId;
            this.postId = postId;
        }
    }
}
