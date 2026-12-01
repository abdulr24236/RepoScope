package reposcope.presentation;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import java.awt.Component;
import java.util.function.Consumer;

/** Runs Git calls off the EDT and keeps the UI responsive. */
public final class TaskSupport {

    @FunctionalInterface
    public interface Task {
        void run() throws Exception;
    }

    private final Component parent;
    private final JLabel messageLabel;
    private final Runnable refresh;
    private final Consumer<Boolean> busySetter;

    public TaskSupport(Component parent, JLabel messageLabel, Runnable refresh, Consumer<Boolean> busySetter) {
        this.parent = parent;
        this.messageLabel = messageLabel;
        this.refresh = refresh;
        this.busySetter = busySetter;
    }

    public void run(String busyMessage, Task task) {
        run(busyMessage, task, null);
    }

    public void run(String busyMessage, Task task, Runnable onSuccess) {
        busySetter.accept(true);
        messageLabel.setText(busyMessage);

        new SwingWorker<Exception, Void>() {
            @Override
            protected Exception doInBackground() {
                try {
                    task.run();
                    return null;
                } catch (Exception e) {
                    return e;
                }
            }

            @Override
            protected void done() {
                try {
                    Exception failure = get();
                    if (failure != null) {
                        messageLabel.setText("Error");
                        JOptionPane.showMessageDialog(
                                parent,
                                failure.getMessage() == null ? failure.toString() : failure.getMessage(),
                                "RepoScope",
                                JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    refresh.run();
                    if (onSuccess != null) {
                        onSuccess.run();
                    }
                } catch (Exception e) {
                    messageLabel.setText("Error");
                    JOptionPane.showMessageDialog(parent, e.getMessage(), "RepoScope", JOptionPane.ERROR_MESSAGE);
                } finally {
                    busySetter.accept(false);
                }
            }
        }.execute();
    }
}
