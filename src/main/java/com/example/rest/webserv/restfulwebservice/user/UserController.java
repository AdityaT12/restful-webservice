package com.example.rest.webserv.restfulwebservice.user;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.rest.webserv.restfulwebservice.common.CurrentUser;
import com.example.rest.webserv.restfulwebservice.common.PageResponse;
import com.example.rest.webserv.restfulwebservice.post.PostController;
import com.example.rest.webserv.restfulwebservice.user.UserDtos.ChangePasswordRequest;
import com.example.rest.webserv.restfulwebservice.user.UserDtos.UpdateUserRequest;
import com.example.rest.webserv.restfulwebservice.user.UserDtos.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users")
public class UserController {

    private final UserService service;

    UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List or search users by name (paged)")
    public PageResponse<UserResponse> list(@RequestParam(required = false) String q,
            @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        return PageResponse.of(service.search(q, pageable), u -> u);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a user profile with links")
    public EntityModel<UserResponse> get(@PathVariable Long id) {
        return EntityModel.of(service.get(id),
            linkTo(methodOn(UserController.class).get(id)).withSelfRel(),
            linkTo(UserController.class).withRel("all-users"),
            Link.of(linkTo(PostController.class).toUriComponentsBuilder().queryParam("authorId", id).toUriString(), "posts"));
    }

    @GetMapping("/me")
    @Operation(summary = "Get the signed-in user")
    public UserResponse me() {
        return service.get(CurrentUser.id());
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Update profile fields (self or admin). Only sent fields change.")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest req) {
        return service.update(id, req);
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Change your password")
    public void changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        service.changePassword(req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Soft-delete a user (self or admin)")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @PutMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Change a user's role (admin only)")
    public UserResponse changeRole(@PathVariable Long id, @RequestParam User.Role role) {
        return service.changeRole(id, role);
    }
}
