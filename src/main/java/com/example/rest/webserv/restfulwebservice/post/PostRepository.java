package com.example.rest.webserv.restfulwebservice.post;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends JpaRepository<Post, Long> {

    /** Search title/content with optional author and tag filters. Posts of deleted users are hidden. */
    @EntityGraph(attributePaths = "author")
    @Query("""
        select p from Post p
        where p.author.deleted = false
          and (:q is null or lower(p.title) like lower(concat('%', :q, '%'))
                          or lower(p.content) like lower(concat('%', :q, '%')))
          and (:authorId is null or p.author.id = :authorId)
          and (:tag is null or :tag member of p.tags)""")
    Page<Post> search(@Param("q") String q, @Param("authorId") Long authorId, @Param("tag") String tag,
                      Pageable pageable);

    long countByAuthorId(Long authorId);
}
