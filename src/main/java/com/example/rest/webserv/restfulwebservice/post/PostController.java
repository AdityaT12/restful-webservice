package com.example.rest.webserv.restfulwebservice.post;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.net.URI;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.rest.webserv.restfulwebservice.common.PageResponse;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.CommentRequest;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.CommentResponse;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.LikeResponse;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.PostRequest;
import com.example.rest.webserv.restfulwebservice.post.PostDtos.PostResponse;
import com.example.rest.webserv.restfulwebservice.user.UserController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/posts")
@Tag(name = "Posts", description = "Posts, comments and likes")
public class PostController {

    private final PostService service;

    PostController(PostService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List posts", description = "Paged. Filter with q (text), authorId, tag. Sort e.g. sort=likeCount,desc")
    public PageResponse<PostResponse> list(@RequestParam(required = false) String q,
                                           @RequestParam(required = false) Long authorId,
                                           @RequestParam(required = false) String tag,
                                           @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(service.search(q, authorId, tag, cap(pageable)), p -> p);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one post with hypermedia links")
    public EntityModel<PostResponse> get(@PathVariable Long id) {
        PostResponse post = service.get(id);
        return EntityModel.of(post,
            linkTo(methodOn(PostController.class).get(id)).withSelfRel(),
            linkTo(PostController.class).slash(id).slash("comments").withRel("comments"),
            linkTo(UserController.class).slash(post.author().id()).withRel("author"));
    }

    @PostMapping
    @Operation(summary = "Create a post (signed in)")
    public ResponseEntity<PostResponse> create(@Valid @RequestBody PostRequest req) {
        PostResponse created = service.create(req);
        return ResponseEntity.created(URI.create("/api/v1/posts/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a post (owner or admin)")
    public PostResponse update(@PathVariable Long id, @Valid @RequestBody PostRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a post (owner or admin)")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @PutMapping("/{id}/like")
    @Operation(summary = "Like a post (idempotent)")
    public LikeResponse like(@PathVariable Long id) {
        return service.like(id);
    }

    @DeleteMapping("/{id}/like")
    @Operation(summary = "Remove your like (idempotent)")
    public LikeResponse unlike(@PathVariable Long id) {
        return service.unlike(id);
    }

    @GetMapping("/{id}/comments")
    @Operation(summary = "List comments, oldest first")
    public PageResponse<CommentResponse> comments(@PathVariable Long id,
            @PageableDefault(size = 50, sort = "createdAt") Pageable pageable) {
        return PageResponse.of(service.comments(id, cap(pageable)), c -> c);
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a comment (signed in)")
    public CommentResponse addComment(@PathVariable Long id, @Valid @RequestBody CommentRequest req) {
        return service.addComment(id, req);
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a comment (comment author, post owner, or admin)")
    public void deleteComment(@PathVariable Long id, @PathVariable Long commentId) {
        service.deleteComment(id, commentId);
    }

    /** Protect the database from huge page sizes. */
    static Pageable cap(Pageable p) {
        if (p.isUnpaged() || p.getPageSize() <= 100) {
            return p;
        }
        return org.springframework.data.domain.PageRequest.of(p.getPageNumber(), 100, p.getSort());
    }
}
