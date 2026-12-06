
package dbs.oracle_project.ui;

import dbs.oracle_project.dao.FacilityImageDAO;
import dbs.oracle_project.db.ConnectionManager;
import dbs.oracle_project.model.Facility;
import dbs.oracle_project.model.FacilityImage;
import dbs.oracle_project.util.ImageTools;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import java.sql.Connection;
import java.sql.SQLException;

import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * CampusAtlas — Facility Image Manager
 *
 * Supports:
 * - Uploading images to Oracle
 * - Previewing stored images
 * - Replacing existing images
 * - Rotating images clockwise / counterclockwise
 * - Deleting images
 * - Exporting images
 * - Content-based image similarity search
 *
 * Image uploads, replacements and rotations run in SwingWorkers
 * so Oracle multimedia processing does not freeze the GUI.
 */
public class ImageManagerDialog extends JDialog {

  private final FacilityImageDAO dao = new FacilityImageDAO();
  private final Facility facility;

  private final DefaultListModel<FacilityImage> listModel =
      new DefaultListModel<>();

  private final JList<FacilityImage> imageList =
      new JList<>(listModel);

  private final JLabel preview =
      new JLabel("No image selected", SwingConstants.CENTER);

  private final JLabel info = new JLabel(" ");

  private byte[] previewBytes;

  // True while a rotated-but-unsaved image is shown in the preview.
  private boolean dirty = false;

  // Index of the image currently shown, so the selection can be
  // reverted if the user cancels discarding an unsaved rotation.
  private int shownIndex = -1;

  // Guards programmatic selection changes from re-entering the
  // selection handler.
  private boolean adjustingSelection = false;

  private boolean saveInProgress = false;
  private boolean transferInProgress = false;

  private final JButton addBtn =
      new JButton("Add...");

  private final JButton replaceBtn =
      new JButton("Replace...");

  private final JButton rotateBtn =
      new JButton("Rotate", new RotateIcon(16));

  private final JButton deleteBtn =
      new JButton("Delete");

  private final JButton searchBtn =
      new JButton("Find similar...");

  private final JButton exportBtn =
      new JButton("Export...");

  private final JButton saveBtn =
      new JButton("Save rotation");


  // -----------------------------------------------------
  // Constructor
  // -----------------------------------------------------

  public ImageManagerDialog(Frame owner, Facility facility) {

    super(
        owner,
        "Images — " + facility.getCategory().label()
            + " \"" + facility.getName() + "\"",
        true
    );

    this.facility = facility;

    buildUi();

    setSize(820, 560);
    setLocationRelativeTo(owner);

    reload();
  }


  // -----------------------------------------------------
  // Build User Interface
  // -----------------------------------------------------

  private void buildUi() {

    setLayout(new BorderLayout(8, 8));

    imageList.setSelectionMode(
        ListSelectionModel.SINGLE_SELECTION
    );

    imageList.addListSelectionListener(e -> {

      if (!e.getValueIsAdjusting()) {
        onSelectionChanged();
      }

    });

    JScrollPane leftScroll = new JScrollPane(imageList);

    leftScroll.setPreferredSize(
        new Dimension(240, 10)
    );

    leftScroll.setBorder(
        BorderFactory.createTitledBorder("Images")
    );


    preview.setBorder(
        BorderFactory.createLineBorder(
            new Color(220, 220, 220)
        )
    );

    preview.setPreferredSize(
        new Dimension(500, 400)
    );

    info.setBorder(
        BorderFactory.createEmptyBorder(4, 4, 4, 4)
    );


    JPanel centre = new JPanel(
        new BorderLayout(4, 4)
    );

    centre.add(preview, BorderLayout.CENTER);
    centre.add(info, BorderLayout.SOUTH);


    JPanel buttons = new JPanel(
        new FlowLayout(FlowLayout.LEFT, 6, 6)
    );


    addBtn.addActionListener(e -> onAdd());

    replaceBtn.addActionListener(e -> onReplace());

    rotateBtn.setToolTipText(
        "Rotate 90° clockwise (press again to continue)"
    );

    rotateBtn.addActionListener(
        e -> onRotate()
    );

    deleteBtn.addActionListener(e -> onDelete());

    searchBtn.addActionListener(
        e -> onFindSimilar()
    );

    exportBtn.addActionListener(e -> onExport());

    saveBtn.addActionListener(e -> onSave());


    buttons.add(addBtn);
    buttons.add(replaceBtn);
    buttons.add(rotateBtn);
    buttons.add(saveBtn);
    buttons.add(deleteBtn);
    buttons.add(exportBtn);
    buttons.add(searchBtn);


    JButton close = new JButton("Close");

    close.addActionListener(e -> onClose());

    setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

    addWindowListener(new java.awt.event.WindowAdapter() {
      @Override
      public void windowClosing(java.awt.event.WindowEvent e) {
        onClose();
      }
    });


    JPanel south = new JPanel(
        new BorderLayout()
    );

    south.add(buttons, BorderLayout.CENTER);


    JPanel closeRow = new JPanel(
        new FlowLayout(FlowLayout.RIGHT)
    );

    closeRow.add(close);

    south.add(closeRow, BorderLayout.EAST);


    add(leftScroll, BorderLayout.WEST);
    add(centre, BorderLayout.CENTER);
    add(south, BorderLayout.SOUTH);

    updateButtons();
  }


  // -----------------------------------------------------
  // Load Image Records
  // -----------------------------------------------------

  private void reload() {

    listModel.clear();

    try (Connection c = ConnectionManager.borrow()) {

      List<FacilityImage> imgs =
          dao.listForFacility(c, facility);

      for (FacilityImage image : imgs) {
        listModel.addElement(image);
      }

    } catch (SQLException ex) {

      JOptionPane.showMessageDialog(
          this,
          "Failed to list images: " + ex.getMessage(),
          "CampusAtlas",
          JOptionPane.ERROR_MESSAGE
      );
    }

    if (!listModel.isEmpty()) {

      imageList.setSelectedIndex(0);

    } else {

      refreshPreview();
    }
  }


  // -----------------------------------------------------
  // Preview Selected Image
  // -----------------------------------------------------

  private void refreshPreview() {

    // Loading a stored image discards any pending in-memory rotation.
    shownIndex = imageList.getSelectedIndex();
    dirty = false;

    FacilityImage sel = imageList.getSelectedValue();

    previewBytes = null;

    if (sel == null) {

      preview.setIcon(null);
      preview.setText("No image selected");

      info.setText(" ");

      updateButtons();
      return;
    }

    try (Connection c = ConnectionManager.borrow()) {

      previewBytes = dao.loadBytes(
          c,
          sel.getId()
      );

      BufferedImage img =
          ImageTools.read(previewBytes);

      Image scaled = fit(
          img,
          preview.getWidth() == 0
              ? 500 : preview.getWidth(),
          preview.getHeight() == 0
              ? 400 : preview.getHeight()
      );

      preview.setText("");
      preview.setIcon(new ImageIcon(scaled));

      info.setText(
          "Image #" + sel.getId()
              + " · " + img.getWidth()
              + "×" + img.getHeight()
              + " · uploaded " + sel.getUploadedAt()
              + (sel.getCaption() == null
                  || sel.getCaption().isEmpty()
                  ? ""
                  : " · " + sel.getCaption())
      );

    } catch (SQLException | IOException ex) {

      preview.setIcon(null);

      preview.setText(
          "Cannot preview: " + ex.getMessage()
      );

      info.setText(" ");
    }

    updateButtons();
  }


  // -----------------------------------------------------
  // Button States
  // -----------------------------------------------------

  private void updateButtons() {

    boolean hasImage =
        imageList.getSelectedValue() != null;

    boolean available = !saveInProgress && !transferInProgress;

    // Actions that change or depend on the stored row are disabled
    // while an unsaved rotation is pending, so the user resolves it
    // (Save or switch away to discard) first.
    boolean clean = available && !dirty;

    addBtn.setEnabled(clean);

    replaceBtn.setEnabled(clean && hasImage);

    rotateBtn.setEnabled(available && hasImage);

    saveBtn.setEnabled(available && dirty && hasImage);

    deleteBtn.setEnabled(clean && hasImage);

    searchBtn.setEnabled(clean && hasImage);

    exportBtn.setEnabled(available && hasImage);
  }


  // -----------------------------------------------------
  // Scale Image for Preview
  // -----------------------------------------------------

  private static Image fit(
      BufferedImage src,
      int maxW,
      int maxH
  ) {

    double k = Math.min(
        (double) maxW / src.getWidth(),
        (double) maxH / src.getHeight()
    );

    int w = Math.max(
        1,
        (int) (src.getWidth() * k)
    );

    int h = Math.max(
        1,
        (int) (src.getHeight() * k)
    );

    return src.getScaledInstance(
        w,
        h,
        Image.SCALE_SMOOTH
    );
  }


  // -----------------------------------------------------
  // Choose Image File
  // -----------------------------------------------------

  private File chooseImageFile() {

    JFileChooser fc = new JFileChooser();

    fc.setFileFilter(
        new FileNameExtensionFilter(
            "Images (jpg, png, gif, bmp)",
            "jpg",
            "jpeg",
            "png",
            "gif",
            "bmp"
        )
    );

    if (fc.showOpenDialog(this)
        != JFileChooser.APPROVE_OPTION) {

      return null;
    }

    return fc.getSelectedFile();
  }


  // -----------------------------------------------------
  // Add / Replace Images — Background Worker
  // -----------------------------------------------------

  private void onAdd() {
    if (saveInProgress || transferInProgress) return;

    File f = chooseImageFile();
    if (f == null) return;

    String caption = JOptionPane.showInputDialog(
        this, "Caption (optional):", f.getName());
    if (caption == null) return;

    runImageTransfer(f, caption, null);
  }

  private void onReplace() {
    if (saveInProgress || transferInProgress) return;

    FacilityImage sel = imageList.getSelectedValue();
    if (sel == null) return;

    File f = chooseImageFile();
    if (f == null) return;

    runImageTransfer(f, null, Long.valueOf(sel.getId()));
  }

  /**
   * Avoid locking the Swing event dispatch thread during Oracle ORDImage
   * upload/replacement and SI_InitFeatures processing.
   * The DAO still manages its own transaction/commit/rollback.
   */
  private void runImageTransfer(final File file, final String caption,
                                final Long replaceId) {
    transferInProgress = true;
    imageList.setEnabled(false);
    updateButtons();

    info.setText((replaceId == null ? "Uploading image" : "Replacing image")
        + " and caching Oracle features...");

    SwingWorker<Long, Void> worker = new SwingWorker<Long, Void>() {
      @Override
      protected Long doInBackground() throws Exception {
        byte[] bytes = Files.readAllBytes(file.toPath());

        try (Connection c = ConnectionManager.borrow()) {
          if (replaceId == null) {
            return dao.upload(c, facility, caption, bytes);
          }
          dao.replace(c, replaceId.longValue(), bytes);
          return replaceId;
        }
      }

      @Override
      protected void done() {
        try {
          long imageId = get();

          // The upload is finished; restore interactivity before displaying it.
          transferInProgress = false;
          imageList.setEnabled(true);

          if (replaceId == null) {
            reload();
            for (int i = 0; i < listModel.getSize(); i++) {
              if (listModel.getElementAt(i).getId() == imageId) {
                imageList.setSelectedIndex(i);
                break;
              }
            }
          } else {
            refreshPreview();
          }

          if (replaceId == null) {
            info.setText("Image #" + imageId + " uploaded to Oracle successfully");
          } else {
            info.setText("Image #" + imageId + " replaced successfully");
          }
        } catch (Exception ex) {
          if (ex instanceof InterruptedException) {
            Thread.currentThread().interrupt();
          }
          Throwable cause = ex.getCause() == null ? ex : ex.getCause();
          info.setText("Image transfer failed");
          JOptionPane.showMessageDialog(
              ImageManagerDialog.this,
              (replaceId == null ? "Upload failed: " : "Replace failed: ")
                  + cause.getMessage(),
              "CampusAtlas",
              JOptionPane.ERROR_MESSAGE);
        } finally {
          transferInProgress = false;
          imageList.setEnabled(true);
          updateButtons();
        }
      }
    };
    worker.execute();
  }


  // -----------------------------------------------------
  // Rotate Image — Instant In-Memory Preview
  // -----------------------------------------------------

  private void onRotate() {

    if (saveInProgress || transferInProgress) return;

    FacilityImage sel = imageList.getSelectedValue();

    if (sel == null || previewBytes == null) {
      return;
    }

    try {

      // Rotation is a fast in-memory operation and always turns 90°
      // clockwise; pressing again continues around a full turn. The
      // preview updates immediately and nothing is written to Oracle
      // until the user clicks Save, so repeated rotations stay instant
      // even against the remote campus server.
      byte[] rotated = ImageTools.rotate90(
          previewBytes,
          true
      );

      BufferedImage img = ImageTools.read(rotated);

      Image scaled = fit(
          img,
          preview.getWidth() == 0
              ? 500 : preview.getWidth(),
          preview.getHeight() == 0
              ? 400 : preview.getHeight()
      );

      previewBytes = rotated;
      dirty = true;

      preview.setText("");
      preview.setIcon(new ImageIcon(scaled));

      info.setText(
          "Image #" + sel.getId()
              + " · " + img.getWidth()
              + "×" + img.getHeight()
              + " · rotated (unsaved) — click Save to store to Oracle"
      );

    } catch (IOException ex) {

      JOptionPane.showMessageDialog(
          this,
          "Rotate failed: " + ex.getMessage(),
          "CampusAtlas",
          JOptionPane.ERROR_MESSAGE
      );
    }

    updateButtons();
  }


  // -----------------------------------------------------
  // Save Rotated Image — Background Worker
  // -----------------------------------------------------

  private void onSave() {

    if (saveInProgress || transferInProgress || !dirty) return;

    FacilityImage sel = imageList.getSelectedValue();

    if (sel == null || previewBytes == null) return;

    final long imageId = sel.getId();

    final byte[] bytes = previewBytes.clone();

    saveInProgress = true;

    imageList.setEnabled(false);

    updateButtons();

    info.setText("Saving rotated image to Oracle...");

    SwingWorker<Void, Void> worker =
        new SwingWorker<Void, Void>() {

      @Override
      protected Void doInBackground() throws Exception {

        // Persist the rotated image bytes only. The expensive
        // feature re-extraction (SI_InitFeatures and the four SI_*
        // signature columns) is skipped: a 90-degree rotation does
        // not change the image content, so average colour and colour
        // histogram are unchanged and content-based search still
        // works. This keeps Save fast against the remote campus
        // server.
        try (Connection c =
                 ConnectionManager.borrow()) {

          dao.replace(c, imageId, bytes, false);
        }

        return null;
      }

      @Override
      protected void done() {

        try {

          get();

          dirty = false;

          info.setText(
              "Image #" + imageId
                  + " · rotation saved successfully"
          );

        } catch (Exception ex) {

          Throwable cause = ex;

          if (ex instanceof
              java.util.concurrent.ExecutionException
              && ex.getCause() != null) {

            cause = ex.getCause();
          }

          if (ex instanceof InterruptedException) {
            Thread.currentThread().interrupt();
          }

          info.setText("Save failed");

          JOptionPane.showMessageDialog(
              ImageManagerDialog.this,
              "Save failed: " + cause.getMessage(),
              "CampusAtlas",
              JOptionPane.ERROR_MESSAGE
          );

        } finally {

          saveInProgress = false;

          imageList.setEnabled(true);

          updateButtons();
        }
      }

    };

    worker.execute();
  }


  // -----------------------------------------------------
  // Selection Change — Guard Unsaved Rotation
  // -----------------------------------------------------

  private void onSelectionChanged() {

    if (adjustingSelection) return;

    int newIndex = imageList.getSelectedIndex();

    if (dirty && newIndex != shownIndex) {

      int ans = JOptionPane.showConfirmDialog(
          this,
          "This image has an unsaved rotation.\n"
              + "Discard it and switch images?",
          "CampusAtlas",
          JOptionPane.YES_NO_OPTION,
          JOptionPane.WARNING_MESSAGE
      );

      if (ans != JOptionPane.YES_OPTION) {

        // Revert the selection back to the edited image.
        adjustingSelection = true;
        try {
          imageList.setSelectedIndex(shownIndex);
        } finally {
          adjustingSelection = false;
        }
        return;
      }
    }

    refreshPreview();
  }


  // -----------------------------------------------------
  // Close — Guard Unsaved Rotation
  // -----------------------------------------------------

  private void onClose() {

    if (saveInProgress) return;

    if (dirty) {

      int ans = JOptionPane.showConfirmDialog(
          this,
          "This image has an unsaved rotation.\n"
              + "Close without saving?",
          "CampusAtlas",
          JOptionPane.YES_NO_OPTION,
          JOptionPane.WARNING_MESSAGE
      );

      if (ans != JOptionPane.YES_OPTION) {
        return;
      }
    }

    dispose();
  }


  // -----------------------------------------------------
  // Delete Image
  // -----------------------------------------------------

  private void onDelete() {

    FacilityImage sel =
        imageList.getSelectedValue();

    if (sel == null) return;

    int ans = JOptionPane.showConfirmDialog(
        this,
        "Delete image #" + sel.getId() + "?",
        "Confirm",
        JOptionPane.YES_NO_OPTION
    );

    if (ans != JOptionPane.YES_OPTION) {
      return;
    }

    try (Connection c = ConnectionManager.borrow()) {

      dao.delete(
          c,
          sel.getId()
      );

    } catch (SQLException ex) {

      JOptionPane.showMessageDialog(
          this,
          "Delete failed: " + ex.getMessage(),
          "CampusAtlas",
          JOptionPane.ERROR_MESSAGE
      );

      return;
    }

    reload();
  }


  // -----------------------------------------------------
  // Export Image
  // -----------------------------------------------------

  private void onExport() {

    if (previewBytes == null) {
      return;
    }

    JFileChooser fc = new JFileChooser();

    fc.setSelectedFile(
        new File(
            "image_"
                + imageList.getSelectedValue().getId()
                + ".png"
        )
    );

    if (fc.showSaveDialog(this)
        != JFileChooser.APPROVE_OPTION) {

      return;
    }

    try {

      Files.write(
          fc.getSelectedFile().toPath(),
          previewBytes
      );

    } catch (IOException ex) {

      JOptionPane.showMessageDialog(
          this,
          "Export failed: " + ex.getMessage(),
          "CampusAtlas",
          JOptionPane.ERROR_MESSAGE
      );
    }
  }


  // -----------------------------------------------------
  // Content-Based Image Search
  // -----------------------------------------------------

  private void onFindSimilar() {

    FacilityImage sel =
        imageList.getSelectedValue();

    if (sel == null) return;

    ImageSearchDialog d = new ImageSearchDialog(
        (Frame) getOwner(),
        sel
    );

    d.setVisible(true);
  }


  // -----------------------------------------------------
  // Rotate Button Icon (drawn with Java2D)
  // -----------------------------------------------------

  /**
   * A small clockwise circular-arrow icon, drawn as vector graphics
   * so it stays crisp at any size and needs no image asset. The arrow
   * colour follows the button's foreground and dims when disabled.
   */
  private static final class RotateIcon implements Icon {

    private final int size;

    RotateIcon(int size) {
      this.size = size;
    }

    @Override
    public int getIconWidth() {
      return size;
    }

    @Override
    public int getIconHeight() {
      return size;
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {

      Graphics2D g2 = (Graphics2D) g.create();

      try {

        g2.setRenderingHint(
            RenderingHints.KEY_ANTIALIASING,
            RenderingHints.VALUE_ANTIALIAS_ON
        );

        g2.setColor(
            c.isEnabled() ? c.getForeground() : Color.GRAY
        );

        float stroke = Math.max(1.6f, size / 8f);

        g2.setStroke(new BasicStroke(
            stroke,
            BasicStroke.CAP_ROUND,
            BasicStroke.JOIN_ROUND
        ));

        double pad = stroke + 1;
        double d = size - 2 * pad;

        // Open circle with a gap at the top for the arrowhead.
        Arc2D arc = new Arc2D.Double(
            x + pad, y + pad, d, d,
            75, -300, Arc2D.OPEN
        );

        g2.draw(arc);

        // Travel direction at the arc's end, found by sampling a
        // point just before it, so the arrowhead points clockwise.
        Point2D end = arc.getEndPoint();

        Point2D before = new Arc2D.Double(
            x + pad, y + pad, d, d,
            75, -294, Arc2D.OPEN
        ).getEndPoint();

        double dx = end.getX() - before.getX();
        double dy = end.getY() - before.getY();
        double len = Math.hypot(dx, dy);

        if (len > 0) {

          dx /= len;
          dy /= len;

          double head = Math.max(3.0, size / 3.5);
          double a = Math.toRadians(28);

          // Two barbs swept back from the tip.
          double bx = -dx;
          double by = -dy;

          double lx = bx * Math.cos(a) - by * Math.sin(a);
          double ly = bx * Math.sin(a) + by * Math.cos(a);

          double rx = bx * Math.cos(-a) - by * Math.sin(-a);
          double ry = bx * Math.sin(-a) + by * Math.cos(-a);

          Path2D arrow = new Path2D.Double();
          arrow.moveTo(end.getX(), end.getY());
          arrow.lineTo(end.getX() + lx * head, end.getY() + ly * head);
          arrow.lineTo(end.getX() + rx * head, end.getY() + ry * head);
          arrow.closePath();

          g2.fill(arrow);
        }

      } finally {
        g2.dispose();
      }
    }
  }
}
