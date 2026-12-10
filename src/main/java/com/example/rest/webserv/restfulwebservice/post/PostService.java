package com.example.rest.webserv.restfulwebservice.post;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rest.webserv.restfulwebservice.common.ApiException;
import com.example.rest.webserv.restfulwebservice.common.CurrentUser;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.CommentRequest;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.CommentResponse;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.LikeResponse;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.PostRequest;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.PostResponse;
import com.example.rest.webserv.restfulwebservice.user.User;
import com.example.rest.webserv.restfulwebservice.user.UserRepository;

@Service
@Transactional(readOnly = true)
public class PostService {

    /** Domain event: other parts of the app (notifications, webhooks, search index) can listen. */
    public record PostEvent(String type, Long postId, Long actorId) {
    }

    private final PostRepository posts;
    private final CommentRepository comments;
    private final PostLikeRepository likes;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    PostService(PostRepository posts, CommentRepository comments, PostLikeRepository likes, UserRepository users,
                ApplicationEventPublisher events) {
        this.posts = posts;
        this.comments = comments;
        this.likes = likes;
        this.users = users;
        this.events = events;
    }

    public Page<PostResponse> search(String q, Long authorId, String tag, Pageable pageable) {
        String tagFilter = (tag == null || tag.isBlank()) ? null : tag.trim().toLowerCase();
        String text = (q == null || q.isBlank()) ? null : q.trim();
        return posts.search(text, authorId, tagFilter, pageable).map(PostResponse::from);
    }

    public PostResponse get(Long id) {
        return PostResponse.from(load(id));
    }

    @Transactional
    public PostResponse create(PostRequest req) {
        User author = users.findByIdAndDeletedFalse(CurrentUser.id()).orElseThrow(() -> ApiException.notFound("User", CurrentUser.id()));
        Post post = posts.save(new Post(author, req.title(), req.content(), req.tags()));
        events.publishEvent(new PostEvent("POST_CREATED", post.getId(), author.getId()));
        return PostResponse.from(post);
    }

    @Transactional
    public PostResponse update(Long id, PostRequest req) {
        Post post = load(id);
        CurrentUser.requireOwnerOrAdmin(post.getAuthor().getId());
        post.setTitle(req.title());
        post.setContent(req.content());
        post.setTags(req.tags());
        posts.flush(); // refresh updatedAt in the response
        return PostResponse.from(post);
    }

    @Transactional
    public void delete(Long id) {
        Post post = load(id);
        CurrentUser.requireOwnerOrAdmin(post.getAuthor().getId());
        // Listeners (bookmarks, notifications) remove their rows first, so foreign keys stay valid.
        events.publishEvent(new PostEvent("POST_DELETING", id, CurrentUser.id()));
        likes.deleteByPostId(id);
        comments.deleteByPostId(id);
        posts.delete(post);
        events.publishEvent(new PostEvent("POST_DELETED", id, CurrentUser.id()));
    }

    /** Idempotent: liking twice keeps one like. */
    @Transactional
    public LikeResponse like(Long id) {
        Post post = load(id);
        Long userId = CurrentUser.id();
        if (!likes.existsByPostIdAndUserId(id, userId)) {
            likes.save(new PostLike(id, userId));
            post.changeLikes(1);
            events.publishEvent(new PostEvent("POST_LIKED", id, userId));
        }
        return new LikeResponse(id, true, post.getLikeCount());
    }

    @Transactional
    public LikeResponse unlike(Long id) {
        Post post = load(id);
        if (likes.deleteByPostIdAndUserId(id, CurrentUser.id()) > 0) {
            post.changeLikes(-1);
        }
        return new LikeResponse(id, false, post.getLikeCount());
    }

    public Page<CommentResponse> comments(Long postId, Pageable pageable) {
        load(postId);
        return comments.findByPostId(postId, pageable).map(CommentResponse::from);
    }

    @Transactional
    public CommentResponse addComment(Long postId, CommentRequest req) {
        Post post = load(postId);
        User author = users.findByIdAndDeletedFalse(CurrentUser.id()).orElseThrow(() -> ApiException.notFound("User", CurrentUser.id()));
        Comment comment = comments.save(new Comment(post, author, req.text()));
        post.changeComments(1);
        events.publishEvent(new PostEvent("COMMENT_ADDED", postId, author.getId()));
        return CommentResponse.from(comment);
    }

    @Transactional
    public void deleteComment(Long postId, Long commentId) {
        Comment comment = comments.findById(commentId)
            .filter(c -> c.getPost().getId().equals(postId))
            .orElseThrow(() -> ApiException.notFound("Comment", commentId));
        // The comment author, the post owner, or an admin can remove a comment.
        Long me = CurrentUser.id();
        if (!CurrentUser.isAdmin() && !comment.getAuthor().getId().equals(me)
                && !comment.getPost().getAuthor().getId().equals(me)) {
            throw ApiException.forbidden("Only the comment author, post owner, or an admin can do this");
        }
        comment.getPost().changeComments(-1);
        comments.delete(comment);
    }

    private Post load(Long id) {
        return posts.findById(id)
            .filter(p -> !p.getAuthor().isDeleted())
            .orElseThrow(() -> ApiException.notFound("Post", id));
    }
}
