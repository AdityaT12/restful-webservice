package com.example.rest.webserv.restfulwebservice.user;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Soft-deleted users are excluded by every query used by the API. */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByIdAndDeletedFalse(Long id);

    Optional<User> findByEmailIgnoreCaseAndDeletedFalse(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("""
        select u from User u
        where u.deleted = false
          and (cast(:q as String) is null or lower(u.name) like lower(concat('%', cast(:q as String), '%')))""")
    Page<User> search(@Param("q") String q, Pageable pageable);
}
