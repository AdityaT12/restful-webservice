package com.example.rest.webserv.restfulwebservice.user;

import java.time.Instant;
import java.time.LocalDate;

import org.springframework.hateoas.server.core.Relation;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

/** Request and response shapes for users. Entities are never exposed directly. */
public final class UserDtos {

    private UserDtos() {
    }

    public record RegisterRequest(
        @NotBlank @Size(min = 2, max = 100, message = "{user.name.size}") String name,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 72, message = "{user.password.size}") String password,
        @Past(message = "{user.birthDate.past}") LocalDate birthDate) {
    }

    public record UpdateUserRequest(
        @Size(min = 2, max = 100, message = "{user.name.size}") String name,
        @Past(message = "{user.birthDate.past}") LocalDate birthDate,
        @Size(max = 500) String bio) {
    }

    public record ChangePasswordRequest(
        @NotBlank String currentPassword,
        @NotBlank @Size(min = 8, max = 72, message = "{user.password.size}") String newPassword) {
    }

    @Relation(collectionRelation = "users")
    public record UserResponse(Long id, String name, LocalDate birthDate, String bio, String role,
                               long postCount, Instant createdAt) {
    }
}
