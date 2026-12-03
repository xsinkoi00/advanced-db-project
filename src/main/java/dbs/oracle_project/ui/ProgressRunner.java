package dbs.oracle_project.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Window;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;

/**
 * Runs a blocking task off the Event Dispatch Thread while showing a modal,
 * indeterminate "please wait" dialog. The dialog appears immediately, closes
 * automatically when the task finishes, and the success/failure callbacks run
 * back on the EDT so they may safely touch Swing components.
 */
public final class ProgressRunner {

  private ProgressRunner() {}

  /** A task that may throw a checked exception, used for void work. */
  @FunctionalInterface
  public interface ThrowingRunnable {
    void run() throws Exception;
  }

  public static <T> void run(Component parent, String message, Callable<T> task,
      Consumer<? super T> onSuccess, Consumer<Throwable> onError) {
    Window owner;
    if (parent == null) {
      owner = null;
    } else if (parent instanceof Window) {
      owner = (Window) parent; // e.g. a JDialog passed as its own parent
    } else {
      owner = SwingUtilities.getWindowAncestor(parent);
    }
    JDialog dialog = new JDialog(owner, "CampusAtlas", JDialog.ModalityType.APPLICATION_MODAL);
    dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
    dialog.setResizable(false);

    JProgressBar bar = new JProgressBar();
    bar.setIndeterminate(true);

    JPanel panel = new JPanel(new BorderLayout(0, 10));
    panel.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
    panel.add(new JLabel(message), BorderLayout.NORTH);
    panel.add(bar, BorderLayout.CENTER);
    panel.setPreferredSize(new Dimension(320, 90));
    dialog.setContentPane(panel);
    dialog.pack();
    dialog.setLocationRelativeTo(owner);

    SwingWorker<T, Void> worker = new SwingWorker<T, Void>() {
      @Override protected T doInBackground() throws Exception {
        return task.call();
      }

      @Override protected void done() {
        dialog.dispose();
        try {
          T result = get();
          if (onSuccess != null) onSuccess.accept(result);
        } catch (InterruptedException ex) {
          Thread.currentThread().interrupt();
        } catch (ExecutionException ex) {
          if (onError != null) {
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            onError.accept(cause);
          }
        }
      }
    };

    // execute() then setVisible() with no yield in between: SwingWorker delivers
    // done() via invokeLater on the EDT, so it cannot run until the modal dialog's
    // event loop starts. The dialog is therefore always shown before it is closed.
    worker.execute();
    dialog.setVisible(true); // blocks on the EDT until done() disposes the dialog
  }

  public static void run(Component parent, String message, ThrowingRunnable task,
      Runnable onSuccess, Consumer<Throwable> onError) {
    run(parent, message, () -> {
      task.run();
      return null;
    }, ignored -> {
      if (onSuccess != null) onSuccess.run();
    }, onError);
  }
}
