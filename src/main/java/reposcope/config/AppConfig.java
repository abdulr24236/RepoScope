package reposcope.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Loads runtime configuration from {@code /application.properties}.
 * Maven resource filtering fills the database profile values at build time.
 */
public final class AppConfig {

    private static final AppConfig INSTANCE = new AppConfig(load());

    private final Properties properties;

    private AppConfig(Properties properties) {
        this.properties = properties;
    }

    public static AppConfig get() {
        return INSTANCE;
    }

    public String gitExecutable() {
        return properties.getProperty("git.executable", "git");
    }

    public String databaseDriver() {
        return properties.getProperty("db.driver", "org.h2.Driver");
    }

    public String databaseUrl() {
        return properties.getProperty("db.url", "jdbc:h2:mem:reposcope;DB_CLOSE_DELAY=-1");
    }

    public String databaseUsername() {
        return properties.getProperty("db.username", "sa");
    }

    public String databasePassword() {
        return properties.getProperty("db.password", "");
    }

    public String databaseDialect() {
        return properties.getProperty("db.dialect", "org.hibernate.dialect.H2Dialect");
    }

    public String databaseSchemaMode() {
        return properties.getProperty("db.hbm2ddl", "create-drop");
    }

    private static Properties load() {
        Properties defaults = new Properties();
        defaults.setProperty("git.executable", "git");
        defaults.setProperty("db.driver", "org.h2.Driver");
        defaults.setProperty("db.url", "jdbc:h2:mem:reposcope;DB_CLOSE_DELAY=-1");
        defaults.setProperty("db.username", "sa");
        defaults.setProperty("db.password", "");
        defaults.setProperty("db.dialect", "org.hibernate.dialect.H2Dialect");
        defaults.setProperty("db.hbm2ddl", "create-drop");

        try (InputStream in = AppConfig.class.getResourceAsStream("/application.properties")) {
            if (in != null) {
                defaults.load(in);
            }
        } catch (IOException ignored) {
            // Fall back to safe defaults when the resource is missing or unreadable.
        }
        return defaults;
    }
}
