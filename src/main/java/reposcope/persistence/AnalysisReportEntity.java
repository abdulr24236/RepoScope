package reposcope.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.Instant;

/** JPA entity for a saved analysis report. */
@Entity
@Table(name = "analysis_reports")
public class AnalysisReportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 1024)
    private String repositoryPath;

    @Column(nullable = false)
    private String reportType;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private Instant createdAt;

    @Lob
    @Column(nullable = false)
    private String content;

    protected AnalysisReportEntity() {
        // Required by Hibernate.
    }

    public AnalysisReportEntity(
            String repositoryPath, String reportType, String title,
            Instant createdAt, String content) {
        this.repositoryPath = repositoryPath;
        this.reportType = reportType;
        this.title = title;
        this.createdAt = createdAt;
        this.content = content;
    }

    public Long getId() {
        return id;
    }

    public String getRepositoryPath() {
        return repositoryPath;
    }

    public String getReportType() {
        return reportType;
    }

    public String getTitle() {
        return title;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getContent() {
        return content;
    }
}
