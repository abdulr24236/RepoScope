package reposcope.persistence;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import reposcope.config.AppConfig;
import reposcope.domain.Branch;
import reposcope.domain.Commit;
import reposcope.domain.Repository;
import reposcope.domain.SavedReport;

import java.time.Instant;
import java.util.List;

/** Hibernate-backed storage for repository metadata, commits and saved reports. */
public final class DatabaseService {

    private static final class FactoryHolder {
        private static final SessionFactory FACTORY = buildFactory();

        private static SessionFactory buildFactory() {
            AppConfig config = AppConfig.get();
            Configuration cfg = new Configuration();
            cfg.addAnnotatedClass(RepositoryEntity.class);
            cfg.addAnnotatedClass(CommitEntity.class);
            cfg.addAnnotatedClass(AnalysisReportEntity.class);
            cfg.setProperty("hibernate.connection.driver_class", config.databaseDriver());
            cfg.setProperty("hibernate.connection.url", config.databaseUrl());
            cfg.setProperty("hibernate.connection.username", config.databaseUsername());
            cfg.setProperty("hibernate.connection.password", config.databasePassword());
            cfg.setProperty("hibernate.dialect", config.databaseDialect());
            cfg.setProperty("hibernate.hbm2ddl.auto", config.databaseSchemaMode());
            cfg.setProperty("hibernate.show_sql", "false");
            cfg.setProperty("hibernate.format_sql", "false");
            return cfg.buildSessionFactory();
        }
    }

    /** Synchronises repository metadata and commit history in one transaction. */
    public void synchronize(Repository repository, List<Commit> commits, List<Branch> branches) {
        String path = repository.path().toAbsolutePath().normalize().toString();
        String branchNames = String.join(",", branches.stream().map(Branch::name).toList());

        inTransaction(session -> {
            RepositoryEntity entity = session.createQuery(
                            "from RepositoryEntity r where r.path = :path", RepositoryEntity.class)
                    .setParameter("path", path)
                    .uniqueResultOptional()
                    .orElseGet(() -> new RepositoryEntity(
                            repository.name(), path, Instant.now(), branchNames));
            entity.setLastSyncedAt(Instant.now());
            entity.setBranchNames(branchNames);
            RepositoryEntity managed = session.merge(entity);

            session.createMutationQuery("delete from CommitEntity c where c.repository.path = :path")
                    .setParameter("path", path)
                    .executeUpdate();

            for (Commit commit : commits) {
                session.persist(new CommitEntity(
                        commit.id(),
                        managed,
                        commit.author(),
                        commit.committedAt(),
                        commit.message(),
                        String.join(",", commit.parentIds())));
            }
        });
    }

    /** Saves a generated analysis report and returns its database ID. */
    public Long saveReport(
            String repositoryPath, String reportType, String title, String content) {
        AnalysisReportEntity entity = new AnalysisReportEntity(
                repositoryPath == null ? "" : repositoryPath,
                reportType,
                title,
                Instant.now(),
                content == null ? "" : content);
        inTransaction(session -> session.persist(entity));
        return entity.getId();
    }

    /** Lists saved reports, newest first. */
    public List<SavedReport> listReports() {
        try (Session session = FactoryHolder.FACTORY.openSession()) {
            return session.createQuery(
                            "select r.id, r.title, r.reportType, r.repositoryPath, r.createdAt "
                                    + "from AnalysisReportEntity r order by r.createdAt desc",
                            Object[].class)
                    .getResultList().stream()
                    .map(row -> new SavedReport(
                            (Long) row[0],
                            (String) row[1],
                            (String) row[2],
                            (String) row[3],
                            (Instant) row[4]))
                    .toList();
        }
    }

    /** Reads the full text of one saved report. */
    public String readReport(Long id) {
        try (Session session = FactoryHolder.FACTORY.openSession()) {
            String content = session.createQuery(
                            "select r.content from AnalysisReportEntity r where r.id = :id", String.class)
                    .setParameter("id", id)
                    .uniqueResultOptional()
                    .orElseThrow(() -> new IllegalArgumentException("Report " + id + " was not found"));
            return content;
        }
    }

    private void inTransaction(java.util.function.Consumer<Session> work) {
        Transaction transaction = null;
        try (Session session = FactoryHolder.FACTORY.openSession()) {
            transaction = session.beginTransaction();
            work.accept(session);
            transaction.commit();
        } catch (RuntimeException e) {
            if (transaction != null && transaction.isActive()) {
                transaction.rollback();
            }
            throw e;
        }
    }
}
