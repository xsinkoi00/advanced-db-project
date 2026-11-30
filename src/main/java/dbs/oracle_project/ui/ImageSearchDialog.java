
package dbs.oracle_project.ui;

import dbs.oracle_project.dao.FacilityImageDAO;
import dbs.oracle_project.dao.FacilityImageDAO.Scored;
import dbs.oracle_project.db.ConnectionManager;
import dbs.oracle_project.model.FacilityImage;
import dbs.oracle_project.util.ImageTools;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;

/**
 * CampusAtlas - Content-based image similarity search.
 *
 * Uses Oracle Multimedia feature extraction and
 * SI_ScoreByFtrList through FacilityImageDAO.
 *
 * Database operations and image decoding are performed
 * in background workers to keep the Swing UI responsive.
 */
public class ImageSearchDialog extends JDialog {

  private final FacilityImageDAO dao = new FacilityImageDAO();
  private final FacilityImage query;

  private final JSlider wAC = slider();
  private final JSlider wCH = slider();
  private final JSlider wPC = slider();
  private final JSlider wTX = slider();

  private final JLabel queryPreview =
      new JLabel("Loading query image...", SwingConstants.CENTER);

  private final JLabel queryInfo = new JLabel(" ");

  private final DefaultListModel<Scored> resultsModel =
      new DefaultListModel<>();

  private final JList<Scored> resultsList =
      new JList<>(resultsModel);

  private final JLabel resultPreview =
      new JLabel("Select a result to preview", SwingConstants.CENTER);

  private final JLabel resultInfo = new JLabel(" ");

  private final JLabel statusLabel =
      new JLabel("Ready to search");

  private final JButton searchBtn = new JButton("Search");
  private final JButton normaliseBtn = new JButton("Normalise");

  private final JProgressBar progress = new JProgressBar();

  private boolean searchBusy = false;
  private long previewRequest = 0;

  private SwingWorker<PreviewData, Void> previewWorker;

  // -----------------------------------------------------
  // Constructor
  // -----------------------------------------------------

  public ImageSearchDialog(Frame owner, FacilityImage query) {

    super(
        owner,
        "Image similarity search - query #" + query.getId(),
        false
    );

    this.query = query;

    setDefaultCloseOperation(DISPOSE_ON_CLOSE);

    buildUi();

    setSize(1100, 640);
    setMinimumSize(new Dimension(980, 560));
    setLocationRelativeTo(owner);

    loadQueryPreview();
  }

  // -----------------------------------------------------
  // Sliders
  // -----------------------------------------------------

  private static JSlider slider() {
    JSlider s = new JSlider(0, 100, 25);
    s.setMajorTickSpacing(25);
    s.setPaintTicks(true);
    s.setPaintLabels(true);
    return s;
  }

  // -----------------------------------------------------
  // Build User Interface
  // -----------------------------------------------------

  private void buildUi() {

    setLayout(new BorderLayout(8, 8));

    // Query image panel

    JPanel left = new JPanel(new BorderLayout(6, 6));

    left.setBorder(
        BorderFactory.createTitledBorder("Query image")
    );

    left.setPreferredSize(new Dimension(430, 500));

    queryPreview.setPreferredSize(new Dimension(280, 260));

    queryPreview.setBorder(
        BorderFactory.createLineBorder(
            new Color(220, 220, 220)
        )
    );

    JPanel queryBox = new JPanel(new BorderLayout(4, 4));
    queryBox.add(queryPreview, BorderLayout.CENTER);
    queryBox.add(queryInfo, BorderLayout.SOUTH);

    left.add(queryBox, BorderLayout.CENTER);

    // Feature weights

    JPanel weights = new JPanel(new GridLayout(4, 2, 6, 6));

    weights.setBorder(
        BorderFactory.createTitledBorder("Feature weights")
    );

    weights.add(new JLabel("Average colour (AC)"));
    weights.add(wAC);

    weights.add(new JLabel("Colour histogram (CH)"));
    weights.add(wCH);

    weights.add(new JLabel("Positional colour (PC)"));
    weights.add(wPC);

    weights.add(new JLabel("Texture (TX)"));
    weights.add(wTX);

    normaliseBtn.addActionListener(
        e -> normaliseSliders()
    );

    searchBtn.addActionListener(
        e -> runSearch()
    );

    JPanel buttons = new JPanel(
        new FlowLayout(FlowLayout.RIGHT)
    );

    buttons.add(normaliseBtn);
    buttons.add(searchBtn);

    JPanel controls = new JPanel(
        new BorderLayout(4, 4)
    );

    controls.add(weights, BorderLayout.CENTER);
    controls.add(buttons, BorderLayout.SOUTH);

    left.add(controls, BorderLayout.SOUTH);

    // Results list

    resultsList.addListSelectionListener(e -> {
      if (!e.getValueIsAdjusting()) {
        refreshResultPreview();
      }
    });

    resultsList.setCellRenderer(
        (list, value, index, isSelected, cellHasFocus) -> {

          JLabel label = new JLabel(
              String.format(
                  Locale.ROOT,
                  "[%s] Image #%d | Facility #%d | Score %.3f",
                  value.category.label(),
                  value.id,
                  value.facilityId,
                  value.similarity
              )
          );

          label.setOpaque(true);

          label.setBackground(
              isSelected
                  ? list.getSelectionBackground()
                  : list.getBackground()
          );

          label.setForeground(
              isSelected
                  ? list.getSelectionForeground()
                  : list.getForeground()
          );

          label.setBorder(
              BorderFactory.createEmptyBorder(5, 6, 5, 6)
          );

          return label;
        }
    );

    // Result preview

    resultPreview.setPreferredSize(
        new Dimension(260, 260)
    );

    resultPreview.setBorder(
        BorderFactory.createLineBorder(
            new Color(220, 220, 220)
        )
    );

    JPanel resultPreviewBox = new JPanel(
        new BorderLayout(4, 4)
    );

    resultPreviewBox.add(
        resultPreview,
        BorderLayout.CENTER
    );

    resultPreviewBox.add(
        resultInfo,
        BorderLayout.SOUTH
    );

    JPanel right = new JPanel(
        new BorderLayout(6, 6)
    );

    right.setBorder(
        BorderFactory.createTitledBorder("Results")
    );

    right.add(
        new JScrollPane(resultsList),
        BorderLayout.CENTER
    );

    right.add(
        resultPreviewBox,
        BorderLayout.EAST
    );

    // Status bar

    JPanel statusBar = new JPanel(
        new BorderLayout(8, 0)
    );

    statusBar.setBorder(
        BorderFactory.createEmptyBorder(5, 10, 5, 10)
    );

    progress.setIndeterminate(true);
    progress.setVisible(false);
    progress.setPreferredSize(new Dimension(120, 12));

    statusBar.add(statusLabel, BorderLayout.CENTER);
    statusBar.add(progress, BorderLayout.EAST);

    add(left, BorderLayout.WEST);
    add(right, BorderLayout.CENTER);
    add(statusBar, BorderLayout.SOUTH);
  }

  // -----------------------------------------------------
  // Load Query Image in Background
  // -----------------------------------------------------

  private void loadQueryPreview() {

    final long imageId = query.getId();

    queryPreview.setText("Loading query image...");

    new SwingWorker<PreviewData, Void>() {

      @Override
      protected PreviewData doInBackground()
          throws Exception {

        long start = System.nanoTime();

        byte[] bytes;

        try (Connection c = ConnectionManager.borrow()) {
          bytes = dao.loadBytes(c, imageId);
        }

        ImageIcon icon = makeThumbnail(bytes, 340, 280);

        return new PreviewData(
            icon,
            elapsedMs(start)
        );
      }

      @Override
      protected void done() {

        try {

          PreviewData data = get();

          queryPreview.setIcon(data.icon);
          queryPreview.setText("");

          queryInfo.setText(
              "Query image #" + imageId
                  + " | Loaded in " + data.millis + " ms"
          );

        } catch (Exception ex) {

          queryPreview.setIcon(null);

          queryPreview.setText(
              "Cannot load query image"
          );

          queryInfo.setText(
              errorMessage(ex)
          );
        }
      }

    }.execute();
  }

  // -----------------------------------------------------
  // Load Selected Result in Background
  // -----------------------------------------------------

  private void refreshResultPreview() {

    Scored selected = resultsList.getSelectedValue();

    // Invalidate any previous preview request.
    final long request = ++previewRequest;

    if (previewWorker != null) {
      previewWorker.cancel(false);
    }

    resultPreview.setIcon(null);
    resultInfo.setText(" ");

    if (selected == null) {

      resultPreview.setText(
          "Select a result to preview"
      );

      return;
    }

    final long imageId = selected.id;

    resultPreview.setText("Loading preview...");

    previewWorker = new SwingWorker<PreviewData, Void>() {

      @Override
      protected PreviewData doInBackground()
          throws Exception {

        long start = System.nanoTime();

        byte[] bytes;

        try (Connection c = ConnectionManager.borrow()) {
          bytes = dao.loadBytes(c, imageId);
        }

        ImageIcon icon = makeThumbnail(
            bytes,
            250,
            260
        );

        return new PreviewData(
            icon,
            elapsedMs(start)
        );
      }

      @Override
      protected void done() {

        // Do not display an outdated preview.
        if (request != previewRequest || isCancelled()) {
          return;
        }

        try {

          PreviewData data = get();

          resultPreview.setIcon(data.icon);
          resultPreview.setText("");

          resultInfo.setText(
              "Image #" + imageId
                  + " | Loaded in " + data.millis + " ms"
          );

        } catch (CancellationException ex) {
          // A newer image was selected.

        } catch (Exception ex) {

          resultPreview.setIcon(null);
          resultPreview.setText("Preview failed");
          resultInfo.setText(errorMessage(ex));
        }
      }

    };

    previewWorker.execute();
  }

  // -----------------------------------------------------
  // Normalise Feature Weights
  // -----------------------------------------------------

  private void normaliseSliders() {

    double sum = wAC.getValue()
        + wCH.getValue()
        + wPC.getValue()
        + wTX.getValue();

    if (sum <= 0) {

      wAC.setValue(25);
      wCH.setValue(25);
      wPC.setValue(25);
      wTX.setValue(25);

      return;
    }

    double factor = 100.0 / sum;

    wAC.setValue(
        (int) Math.round(wAC.getValue() * factor)
    );

    wCH.setValue(
        (int) Math.round(wCH.getValue() * factor)
    );

    wPC.setValue(
        (int) Math.round(wPC.getValue() * factor)
    );

    wTX.setValue(
        (int) Math.round(wTX.getValue() * factor)
    );
  }

  private double[] normalizedWeights() {

    double[] w = {
        wAC.getValue(),
        wCH.getValue(),
        wPC.getValue(),
        wTX.getValue()
    };

    double sum = w[0] + w[1] + w[2] + w[3];

    if (sum <= 0) {
      return new double[] {0.25, 0.25, 0.25, 0.25};
    }

    return new double[] {
        w[0] / sum,
        w[1] / sum,
        w[2] / sum,
        w[3] / sum
    };
  }

  // -----------------------------------------------------
  // Execute Similarity Search in Background
  // -----------------------------------------------------

  private void runSearch() {

    if (searchBusy) return;

    normaliseSliders();

    final double[] weights = normalizedWeights();

    searchBusy = true;
    setSearchControlsEnabled(false);

    resultsModel.clear();

    statusLabel.setText(
        "Searching Oracle multimedia features..."
    );

    progress.setVisible(true);

    new SwingWorker<SearchData, Void>() {

      @Override
      protected SearchData doInBackground()
          throws Exception {

        long start = System.nanoTime();

        long connectionStart = System.nanoTime();

        try (Connection c = ConnectionManager.borrow()) {

          long connectionMs = elapsedMs(connectionStart);

          long queryStart = System.nanoTime();

          List<Scored> rows = dao.findSimilar(
              c,
              query.getId(),
              weights[0],
              weights[1],
              weights[2],
              weights[3]
          );

          long queryMs = elapsedMs(queryStart);

          return new SearchData(
              rows,
              connectionMs,
              queryMs,
              elapsedMs(start)
          );
        }
      }

      @Override
      protected void done() {

        searchBusy = false;
        setSearchControlsEnabled(true);
        progress.setVisible(false);

        try {

          SearchData data = get();

          for (Scored result : data.results) {
            resultsModel.addElement(result);
          }

          statusLabel.setText(
              data.results.size() + " result(s)"
                  + " | Connect: " + data.connectionMs + " ms"
                  + " | SQL/fetch: " + data.queryMs + " ms"
                  + " | Total: " + data.totalMs + " ms"
          );

          if (data.results.isEmpty()) {

            JOptionPane.showMessageDialog(
                ImageSearchDialog.this,
                "No other images with extracted features found.",
                "No results",
                JOptionPane.INFORMATION_MESSAGE
            );

          } else {

            resultsList.setSelectedIndex(0);
          }

        } catch (Exception ex) {

          statusLabel.setText(
              "Search failed"
          );

          JOptionPane.showMessageDialog(
              ImageSearchDialog.this,
              "Search failed: " + errorMessage(ex),
              "CampusAtlas",
              JOptionPane.ERROR_MESSAGE
          );
        }
      }

    }.execute();
  }

  private void setSearchControlsEnabled(boolean enabled) {

    searchBtn.setEnabled(enabled);
    normaliseBtn.setEnabled(enabled);

    wAC.setEnabled(enabled);
    wCH.setEnabled(enabled);
    wPC.setEnabled(enabled);
    wTX.setEnabled(enabled);

    resultsList.setEnabled(enabled);
  }

  // -----------------------------------------------------
  // Image Thumbnail Generation
  // -----------------------------------------------------

  private static ImageIcon makeThumbnail(
      byte[] bytes,
      int maxW,
      int maxH
  ) throws IOException {

    BufferedImage source = ImageTools.read(bytes);

    double factor = Math.min(
        (double) maxW / source.getWidth(),
        (double) maxH / source.getHeight()
    );

    int width = Math.max(
        1,
        (int) Math.round(source.getWidth() * factor)
    );

    int height = Math.max(
        1,
        (int) Math.round(source.getHeight() * factor)
    );

    BufferedImage thumbnail = new BufferedImage(
        width,
        height,
        BufferedImage.TYPE_INT_RGB
    );

    Graphics2D g = thumbnail.createGraphics();

    try {

      g.setColor(Color.WHITE);
      g.fillRect(0, 0, width, height);

      g.setRenderingHint(
          RenderingHints.KEY_INTERPOLATION,
          RenderingHints.VALUE_INTERPOLATION_BILINEAR
      );

      g.drawImage(
          source,
          0,
          0,
          width,
          height,
          null
      );

    } finally {
      g.dispose();
    }

    return new ImageIcon(thumbnail);
  }

  // -----------------------------------------------------
  // Timing and Error Helpers
  // -----------------------------------------------------

  private static long elapsedMs(long start) {

    return (System.nanoTime() - start) / 1_000_000L;
  }

  private static String errorMessage(Throwable error) {

    Throwable cause = error;

    while (cause.getCause() != null
        && cause.getCause() != cause) {

      cause = cause.getCause();
    }

    String message = cause.getMessage();

    return message == null
        ? cause.toString()
        : message;
  }

  // -----------------------------------------------------
  // Worker Result Classes
  // -----------------------------------------------------

  private static final class PreviewData {

    final ImageIcon icon;
    final long millis;

    PreviewData(ImageIcon icon, long millis) {
      this.icon = icon;
      this.millis = millis;
    }
  }

  private static final class SearchData {

    final List<Scored> results;
    final long connectionMs;
    final long queryMs;
    final long totalMs;

    SearchData(
        List<Scored> results,
        long connectionMs,
        long queryMs,
        long totalMs
    ) {

      this.results = results;
      this.connectionMs = connectionMs;
      this.queryMs = queryMs;
      this.totalMs = totalMs;
    }
  }
}
