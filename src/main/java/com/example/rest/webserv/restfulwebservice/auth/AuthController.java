package com.example.rest.webserv.restfulwebservice.auth;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.rest.webserv.restfulwebservice.config.AppProperties;
import com.example.rest.webserv.restfulwebservice.user.User;
import com.example.rest.webserv.restfulwebservice.user.UserDtos.RegisterRequest;
import com.example.rest.webserv.restfulwebservice.user.UserDtos.UserResponse;
import com.example.rest.webserv.restfulwebservice.user.UserRepository;
import com.example.rest.webserv.restfulwebservice.user.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Register and get a JWT")
public class AuthController {

    public record TokenRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn, Long userId, String role) {
    }

    private final UserService userService;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwtEncoder;
    private final AppProperties props;
    // Used when the email is unknown, so the response time does not reveal which emails exist.
    private final String dummyHash;

    AuthController(UserService userService, UserRepository users, PasswordEncoder encoder, JwtEncoder jwtEncoder,
                   AppProperties props) {
        this.userService = userService;
        this.users = users;
        this.encoder = encoder;
        this.jwtEncoder = jwtEncoder;
        this.props = props;
        this.dummyHash = encoder.encode("timing-safe-dummy-password");
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an account")
    public UserResponse register(@Valid @RequestBody RegisterRequest req) {
        return userService.register(req);
    }

    @PostMapping("/token")
    @Operation(summary = "Sign in with email and password, get a bearer token")
    public TokenResponse token(@Valid @RequestBody TokenRequest req) {
        User user = users.findByEmailIgnoreCaseAndDeletedFalse(req.email().trim()).orElse(null);
        String hash = user == null ? dummyHash : user.getPasswordHash();
        if (!encoder.matches(req.password(), hash) || user == null) {
            throw new BadCredentialsException("bad credentials");
        }
        Instant now = Instant.now();
        long ttl = props.jwt().ttl().toSeconds();
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(props.jwt().issuer())
            .issuedAt(now)
            .expiresAt(now.plusSeconds(ttl))
            .subject(user.getEmail())
            .claim("uid", String.valueOf(user.getId()))
            .claim("roles", List.of(user.getRole().name()))
            .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
            JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", ttl, user.getId(), user.getRole().name());
    }
}
