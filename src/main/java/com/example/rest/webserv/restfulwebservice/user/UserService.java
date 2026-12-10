package com.example.rest.webserv.restfulwebservice.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.rest.webserv.restfulwebservice.common.ApiException;
import com.example.rest.webserv.restfulwebservice.common.CurrentUser;
import com.example.rest.webserv.restfulwebservice.post.PostRepository;
import com.example.rest.webserv.restfulwebservice.user.UserDtos.ChangePasswordRequest;
import com.example.rest.webserv.restfulwebservice.user.UserDtos.RegisterRequest;
import com.example.rest.webserv.restfulwebservice.user.UserDtos.UpdateUserRequest;
import com.example.rest.webserv.restfulwebservice.user.UserDtos.UserResponse;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository users;
    private final PostRepository posts;
    private final PasswordEncoder encoder;

    UserService(UserRepository users, PostRepository posts, PasswordEncoder encoder) {
        this.users = users;
        this.posts = posts;
        this.encoder = encoder;
    }

    @Transactional
    public UserResponse register(RegisterRequest req) {
        if (users.existsByEmailIgnoreCase(req.email())) {
            throw ApiException.conflict("Email is already registered");
        }
        User user = new User(req.name().trim(), req.email().trim().toLowerCase(),
            encoder.encode(req.password()), req.birthDate());
        return toResponse(users.save(user));
    }

    public Page<UserResponse> search(String q, Pageable pageable) {
        String text = (q == null || q.isBlank()) ? null : q.trim();
        return users.search(text, pageable).map(this::toResponse);
    }

    public UserResponse get(Long id) {
        return toResponse(load(id));
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest req) {
        CurrentUser.requireOwnerOrAdmin(id);
        User user = load(id);
        if (req.name() != null) {
            user.setName(req.name().trim());
        }
        if (req.birthDate() != null) {
            user.setBirthDate(req.birthDate());
        }
        if (req.bio() != null) {
            user.setBio(req.bio());
        }
        return toResponse(user);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest req) {
        User user = load(CurrentUser.id());
        if (!encoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is wrong");
        }
        user.setPasswordHash(encoder.encode(req.newPassword()));
    }

    @Transactional
    public void delete(Long id) {
        CurrentUser.requireOwnerOrAdmin(id);
        load(id).markDeleted();
    }

    @Transactional
    public UserResponse changeRole(Long id, User.Role role) {
        User user = load(id);
        user.setRole(role);
        return toResponse(user);
    }

    private User load(Long id) {
        return users.findByIdAndDeletedFalse(id).orElseThrow(() -> ApiException.notFound("User", id));
    }

    private UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getBirthDate(), u.getBio(), u.getRole().name(),
            u.getId() == null ? 0 : posts.countByAuthorId(u.getId()), u.getCreatedAt());
    }
}
