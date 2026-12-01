package reposcope.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** JPA entity for a synchronised local repository. */
@Entity
@Table(name = "repositories")
public class RepositoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true, length = 1024)
    private String path;

    @Column(nullable = false)
    private Instant lastSyncedAt;

    @Column(length = 4000)
    private String branchNames;

    protected RepositoryEntity() {
        // Required by Hibernate.
    }

    public RepositoryEntity(String name, String path, Instant lastSyncedAt, String branchNames) {
        this.name = name;
        this.path = path;
        this.lastSyncedAt = lastSyncedAt;
        this.branchNames = branchNames;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPath() {
        return path;
    }

    public Instant getLastSyncedAt() {
        return lastSyncedAt;
    }

    public void setLastSyncedAt(Instant lastSyncedAt) {
        this.lastSyncedAt = lastSyncedAt;
    }

    public String getBranchNames() {
        return branchNames;
    }

    public void setBranchNames(String branchNames) {
        this.branchNames = branchNames;
    }
}
