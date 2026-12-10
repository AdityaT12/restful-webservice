package com.example.rest.webserv.restfulwebservice.config;

import java.time.LocalDate;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.rest.webserv.restfulwebservice.post.Post;
import com.example.rest.webserv.restfulwebservice.post.PostRepository;
import com.example.rest.webserv.restfulwebservice.user.User;
import com.example.rest.webserv.restfulwebservice.user.UserRepository;

/** Loads demo users and posts on an empty database. Turn off with app.seed.enabled=false. */
@Configuration
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
class DataSeeder {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    @Bean
    ApplicationRunner seed(UserRepository users, PostRepository posts, PasswordEncoder encoder,
                           AppProperties props, TransactionTemplate tx) {
        return args -> tx.executeWithoutResult(status -> {
            if (users.count() > 0) {
                return;
            }
            User admin = new User("Admin", "admin@example.com", encoder.encode(props.seed().adminPassword()),
                LocalDate.of(1990, 1, 1));
            admin.setRole(User.Role.ADMIN);
            users.save(admin);
            String demoHash = encoder.encode("password123");
            User ab = users.save(new User("Aditya B", "ab@example.com", demoHash, LocalDate.of(1992, 5, 10)));
            User cd = users.save(new User("Chandra D", "cd@example.com", demoHash, LocalDate.of(1988, 3, 22)));
            posts.save(new Post(ab, "First Post", "Hello from the modernized API!", Set.of("intro")));
            posts.save(new Post(ab, "Spring Boot 4 tips", "Use records for DTOs and ProblemDetail for errors.", Set.of("java", "spring")));
            posts.save(new Post(cd, "Virtual threads", "Java 21 virtual threads make blocking I/O cheap.", Set.of("java")));
            log.info("Seeded demo data: admin@example.com (ADMIN), ab@example.com and cd@example.com (password123)");
        });
    }
}
