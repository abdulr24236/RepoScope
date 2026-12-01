package reposcope.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** JPA entity for a synchronised commit. */
@Entity
@Table(name = "commits")
public class CommitEntity {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repository_id", nullable = false)
    private RepositoryEntity repository;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false)
    private Instant committedAt;

    @Lob
    @Column(nullable = false)
    private String message;

    @Column(length = 2048)
    private String parentIds;

    protected CommitEntity() {
        // Required by Hibernate.
    }

    public CommitEntity(
            String id, RepositoryEntity repository, String author,
            Instant committedAt, String message, String parentIds) {
        this.id = id;
        this.repository = repository;
        this.author = author;
        this.committedAt = committedAt;
        this.message = message;
        this.parentIds = parentIds;
    }

    public String getId() {
        return id;
    }

    public RepositoryEntity getRepository() {
        return repository;
    }

    public String getAuthor() {
        return author;
    }

    public Instant getCommittedAt() {
        return committedAt;
    }

    public String getMessage() {
        return message;
    }

    public String getParentIds() {
        return parentIds;
    }
}
