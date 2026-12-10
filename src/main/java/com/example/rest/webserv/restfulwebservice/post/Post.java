package com.example.rest.webserv.restfulwebservice.post;

import java.util.LinkedHashSet;
import java.util.Set;

import com.example.rest.webserv.restfulwebservice.common.Auditable;
import com.example.rest.webserv.restfulwebservice.user.User;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "post")
public class Post extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 10_000)
    private String content;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    private User author;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "post_tag", joinColumns = @JoinColumn(name = "post_id"))
    @Column(name = "tag", length = 40)
    private Set<String> tags = new LinkedHashSet<>();

    @Column(nullable = false)
    private long likeCount;

    @Column(nullable = false)
    private long commentCount;

    protected Post() {
    }

    public Post(User author, String title, String content, Set<String> tags) {
        this.author = author;
        this.title = title;
        this.content = content;
        setTags(tags);
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public User getAuthor() { return author; }
    public Set<String> getTags() { return tags; }
    public long getLikeCount() { return likeCount; }
    public long getCommentCount() { return commentCount; }

    public void setTags(Set<String> newTags) {
        tags.clear();
        if (newTags != null) {
            newTags.stream().map(t -> t.trim().toLowerCase()).filter(t -> !t.isEmpty()).forEach(tags::add);
        }
    }

    void changeLikes(int delta) { likeCount = Math.max(0, likeCount + delta); }
    void changeComments(int delta) { commentCount = Math.max(0, commentCount + delta); }
}
