package com.example.rest.webserv.restfulwebservice.post;

import java.time.Instant;
import java.util.Set;

import org.springframework.hateoas.server.core.Relation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class PostDtos {

    private PostDtos() {
    }

    public record PostRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 10_000) String content,
        @Size(max = 10) Set<@NotBlank @Size(max = 40) String> tags) {
    }

    public record CommentRequest(@NotBlank @Size(max = 2000) String text) {
    }

    public record AuthorSummary(Long id, String name) {
    }

    @Relation(collectionRelation = "posts")
    public record PostResponse(Long id, String title, String content, Set<String> tags, AuthorSummary author,
                               long likeCount, long commentCount, Instant createdAt, Instant updatedAt) {

        public static PostResponse of(Post p) {
            return from(p);
        }

        static PostResponse from(Post p) {
            return new PostResponse(p.getId(), p.getTitle(), p.getContent(), Set.copyOf(p.getTags()),
                new AuthorSummary(p.getAuthor().getId(), p.getAuthor().getName()),
                p.getLikeCount(), p.getCommentCount(), p.getCreatedAt(), p.getUpdatedAt());
        }
    }

    public record CommentResponse(Long id, Long postId, String text, AuthorSummary author, Instant createdAt) {

        static CommentResponse from(Comment c) {
            return new CommentResponse(c.getId(), c.getPost().getId(), c.getText(),
                new AuthorSummary(c.getAuthor().getId(), c.getAuthor().getName()), c.getCreatedAt());
        }
    }

    public record LikeResponse(Long postId, boolean liked, long likeCount) {
    }
}
