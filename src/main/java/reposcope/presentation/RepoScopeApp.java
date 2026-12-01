package reposcope.presentation;

import javax.swing.SwingUtilities;
import java.nio.file.Path;

/** Entry point for RepoScope. */
public final class RepoScopeApp {

    private RepoScopeApp() {
    }

    public static void main(String[] args) {
        UiTheme.install();

        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame();
            frame.setVisible(true);
            if (args.length > 0 && !args[0].isBlank()) {
                frame.openRepository(Path.of(args[0].trim()));
            }
        });
    }
}
