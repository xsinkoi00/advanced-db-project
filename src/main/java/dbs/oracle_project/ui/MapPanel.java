package dbs.oracle_project.ui;

import dbs.oracle_project.dao.FacilityDAO;
import dbs.oracle_project.db.ConnectionManager;
import dbs.oracle_project.model.Facility;
import dbs.oracle_project.model.FacilityCategory;
import dbs.oracle_project.model.FacilityCategory.GeometryKind;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.MouseWheelEvent;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * Interactive campus map: draw, select, pan, zoom, move and resize facilities.
 *
 * Polygon resize: select a facility, then drag one of its four square handles.
 * Line editing: select a walkway, then drag an individual vertex handle.
 * Changes to existing facilities are saved to Oracle on mouse release.
 */
public class MapPanel extends JComponent {

  public enum Mode { SELECT, DRAW }

  private enum DragMode { NONE, PAN, MOVE, RESIZE_POLYGON, MOVE_LINE_VERTEX }

  private static final int HANDLE_SIZE = 10;
  private static final int HANDLE_HIT_RADIUS = 9;
  private static final double MIN_POLYGON_SIZE = 5.0;

  private final FacilityDAO dao = new FacilityDAO();
  private final List<Facility> facilities = new ArrayList<>();
  private final Set<String> highlightedKeys = new HashSet<>();
  private final List<double[]> drawVertices = new ArrayList<>();

  private Mode mode = Mode.SELECT;
  private FacilityCategory drawCategory;
  private Facility selected;
  private Consumer<Facility> selectionListener = f -> {};

  // Visibility filter (View > Filter facilities). Facilities failing it are
  // hidden from the map and cannot be selected. Default: show everything.
  private Predicate<Facility> filter = f -> true;

  // Screen coordinates = origin + world coordinates * scale (Y is inverted).
  private double scale = 0.6;
  private double originX = 20;
  private double originY = 20;
  private boolean viewInitialised;

  private Point dragLast;
  private DragMode dragMode = DragMode.NONE;
  private int activeHandle = -1;
  private double[] originalCoordinates;
  private double[] originalBounds;
  private boolean geometryChanged;

  public MapPanel() {
    setOpaque(true);
    setBackground(new Color(248, 248, 244));
    setFocusable(true);
    setPreferredSize(new Dimension(900, 700));
    installMouseHandlers();
  }

  public void setSelectionListener(Consumer<Facility> listener) {
    selectionListener = listener == null ? f -> {} : listener;
  }

  public Facility getSelected() {
    return selected;
  }

  public void setSelected(Facility facility) {
    selected = facility;
    selectionListener.accept(facility);
    repaint();
  }

  public void enterSelectMode() {
    mode = Mode.SELECT;
    drawCategory = null;
    drawVertices.clear();
    repaint();
  }

  public void enterDrawMode(FacilityCategory category) {
    mode = Mode.DRAW;
    drawCategory = category;
    drawVertices.clear();
    setSelected(null);
    repaint();
  }

  /** Reload the full facility list from Oracle. */
  public void reload() {
    facilities.clear();
    selected = null;
    clearDrag();
    try (Connection connection = ConnectionManager.borrow()) {
      facilities.addAll(dao.listAll(connection));
    } catch (SQLException ex) {
      showError("Failed to load facilities: " + ex.getMessage());
    }
    selectionListener.accept(null);
    // Refit whenever facilities are reloaded (including on first connection).
    viewInitialised = false;
    repaint();
  }

  public void setHighlighted(java.util.Collection<Facility> matches) {
    highlightedKeys.clear();
    if (matches != null) {
      for (Facility f : matches) highlightedKeys.add(keyOf(f));
    }
    repaint();
  }

  public void clearHighlighted() {
    highlightedKeys.clear();
    repaint();
  }

  public List<Facility> getFacilitiesSnapshot() {
    return new ArrayList<>(facilities);
  }

  /**
   * Apply a visibility filter. Facilities for which {@code predicate} is false
   * are hidden and cannot be selected. Pass {@code null} to show everything.
   */
  public void setFilter(Predicate<Facility> predicate) {
    filter = predicate == null ? f -> true : predicate;
    if (selected != null && !filter.test(selected)) {
      selected = null;
      clearDrag();
      selectionListener.accept(null);
    }
    repaint();
  }

  public void clearFilter() {
    setFilter(null);
  }

  private boolean isVisible(Facility f) {
    return filter.test(f);
  }

  private int hiddenCount() {
    int n = 0;
    for (Facility f : facilities) {
      if (!isVisible(f)) n++;
    }
    return n;
  }

  private static String keyOf(Facility f) {
    return f.getCategory().code() + ":" + f.getId();
  }

  public void deleteSelected() {
    if (selected == null) return;
    int answer = JOptionPane.showConfirmDialog(this,
        "Delete " + selected.getCategory().label() + " \"" + selected.getName() + "\"?",
        "Confirm delete", JOptionPane.YES_NO_OPTION);
    if (answer != JOptionPane.YES_OPTION) return;
    try (Connection connection = ConnectionManager.borrow()) {
      dao.delete(connection, selected);
    } catch (SQLException ex) {
      showError("Delete failed: " + ex.getMessage());
      return;
    }
    reload();
  }

  // ------------------------------------------------------------ Rendering

  @Override
  protected void paintComponent(Graphics g) {
    initViewIfNeeded();
    Graphics2D g2 = (Graphics2D) g.create();
    try {
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
          RenderingHints.VALUE_ANTIALIAS_ON);
      g2.setColor(getBackground());
      g2.fillRect(0, 0, getWidth(), getHeight());

      drawGrid(g2);
      for (Facility f : facilities) {
        if (!isVisible(f)) continue;
        drawFacility(g2, f, f == selected, highlightedKeys.contains(keyOf(f)));
      }
      drawFacilityLabels(g2);
      if (mode == Mode.SELECT && selected != null) drawResizeHandles(g2);
      drawInProgress(g2);
      drawLegend(g2);
      drawModeBanner(g2);
      drawFilterIndicator(g2);
    } finally {
      g2.dispose();
    }
  }

  private void drawGrid(Graphics2D g2) {
    // Fill the whole viewport with grid lines so facilities never float on a
    // blank background, even when moved outside the nominal 0..1000 campus area.
    int step = 100; // world units between grid lines
    while (step * scale < 8) step *= 10; // thin the grid out when zoomed far away

    long startX = (long) Math.floor(screenToWorldX(0) / step) * step;
    long endX = (long) Math.ceil(screenToWorldX(getWidth()) / step) * step;
    long startY = (long) Math.floor(screenToWorldY(getHeight()) / step) * step;
    long endY = (long) Math.ceil(screenToWorldY(0) / step) * step;

    g2.setColor(new Color(230, 230, 225));
    g2.setStroke(new BasicStroke(1f));
    for (long x = startX; x <= endX; x += step) {
      int sx = worldToScreenX(x);
      g2.drawLine(sx, 0, sx, getHeight());
    }
    for (long y = startY; y <= endY; y += step) {
      int sy = worldToScreenY(y);
      g2.drawLine(0, sy, getWidth(), sy);
    }
  }

  private void drawFacility(Graphics2D g2, Facility f, boolean isSelected,
                            boolean queryHit) {
    double[] coords = f.getCoordinates();
    if (coords == null || coords.length < 4) return;
    FacilityCategory category = f.getCategory();

    if (category.geometryKind() == GeometryKind.POLYGON) {
      Polygon polygon = toScreenPolygon(coords);
      if (queryHit) {
        g2.setColor(new Color(255, 230, 80, 180));
        g2.setStroke(new BasicStroke(6f));
        g2.drawPolygon(polygon);
      }
      g2.setColor(withAlpha(category.drawColor(), isSelected ? 220 : 170));
      g2.fillPolygon(polygon);
      g2.setColor(isSelected ? Color.RED : category.drawColor().darker());
      g2.setStroke(new BasicStroke(isSelected ? 2.5f : 1.3f));
      g2.drawPolygon(polygon);
    } else {
      if (queryHit) {
        g2.setColor(new Color(255, 230, 80, 180));
        g2.setStroke(new BasicStroke(7f));
        drawLineSegments(g2, coords);
      }
      g2.setColor(isSelected ? Color.RED : category.drawColor());
      g2.setStroke(new BasicStroke(isSelected ? 3.5f : 2.2f));
      drawLineSegments(g2, coords);
    }

  }

  /**
   * Draw labels after all shapes, prioritising the selected facility and
   * polygons over walkways. Skip labels that would overlap existing labels;
   * the facility can always be selected to reveal its name in the details panel.
   */
  private void drawFacilityLabels(Graphics2D g2) {
    List<Rectangle> used = new ArrayList<>();
    if (selected != null) drawFacilityLabel(g2, selected, true, used);

    for (Facility f : facilities) {
      if (!isVisible(f)) continue;
      if (f != selected && f.getCategory().geometryKind() == GeometryKind.POLYGON) {
        drawFacilityLabel(g2, f, false, used);
      }
    }
    for (Facility f : facilities) {
      if (!isVisible(f)) continue;
      if (f != selected && f.getCategory().geometryKind() == GeometryKind.LINE) {
        drawFacilityLabel(g2, f, false, used);
      }
    }
  }

  private void drawFacilityLabel(Graphics2D g2, Facility f, boolean isSelected,
                                 List<Rectangle> used) {
    double[] coords = f.getCoordinates();
    if (coords == null || coords.length < 4 || f.getName() == null) return;
    if (!isSelected && scale < 0.22
        && f.getCategory().geometryKind() == GeometryKind.LINE) return;

    g2.setFont(getFont().deriveFont(isSelected ? Font.BOLD : Font.PLAIN,
        isSelected ? 12f : 11f));
    java.awt.FontMetrics metrics = g2.getFontMetrics();
    String caption = f.getName();
    int textWidth = metrics.stringWidth(caption);
    double[] centre = centroid(coords);
    int sx = worldToScreenX(centre[0]);
    int sy = worldToScreenY(centre[1]);

    // Try several nearby positions before suppressing a crowded label.
    int[][] offsets = {{8, -8}, {8, 17}, {-8, -8}, {-8, 17},
        {16, -24}, {16, 29}};
    for (int[] offset : offsets) {
      int x = offset[0] > 0 ? sx + offset[0] : sx - textWidth + offset[0];
      int baseline = sy + offset[1];
      Rectangle area = new Rectangle(x - 3,
          baseline - metrics.getAscent() - 3,
          textWidth + 6, metrics.getHeight() + 6);
      if (area.x < 6 || area.y < 6
          || area.x + area.width > getWidth() - 6
          || area.y + area.height > getHeight() - 6) continue;

      boolean collides = false;
      for (Rectangle occupied : used) {
        if (occupied.intersects(area)) {
          collides = true;
          break;
        }
      }
      if (collides) continue;

      g2.setColor(new Color(255, 255, 255, isSelected ? 235 : 210));
      g2.fillRoundRect(area.x, area.y, area.width, area.height, 5, 5);
      g2.setColor(isSelected ? new Color(120, 25, 25) : Color.DARK_GRAY);
      g2.drawString(caption, x, baseline);
      area.grow(3, 3);
      used.add(area);
      return;
    }
  }

  private void drawLineSegments(Graphics2D g2, double[] coords) {
    for (int i = 0; i < coords.length - 2; i += 2) {
      g2.drawLine(worldToScreenX(coords[i]), worldToScreenY(coords[i + 1]),
          worldToScreenX(coords[i + 2]), worldToScreenY(coords[i + 3]));
    }
  }

  /** Square corner handles for polygons, vertex handles for walkways. */
  private void drawResizeHandles(Graphics2D g2) {
    if (selected.getCategory().geometryKind() == GeometryKind.POLYGON) {
      double[] b = bounds(selected.getCoordinates());
      int x1 = worldToScreenX(b[0]);
      int x2 = worldToScreenX(b[2]);
      int y1 = worldToScreenY(b[3]);
      int y2 = worldToScreenY(b[1]);

      g2.setStroke(new BasicStroke(1.2f));
      g2.setColor(new Color(38, 104, 173));
      g2.drawRect(Math.min(x1, x2), Math.min(y1, y2),
          Math.abs(x2 - x1), Math.abs(y2 - y1));
      for (int i = 0; i < 4; i++) {
        double[] xy = polygonHandle(b, i);
        paintHandle(g2, worldToScreenX(xy[0]), worldToScreenY(xy[1]));
      }
    } else {
      double[] coords = selected.getCoordinates();
      for (int i = 0; i < coords.length; i += 2) {
        paintHandle(g2, worldToScreenX(coords[i]), worldToScreenY(coords[i + 1]));
      }
    }
  }

  private void paintHandle(Graphics2D g2, int sx, int sy) {
    int half = HANDLE_SIZE / 2;
    g2.setColor(Color.WHITE);
    g2.fillRect(sx - half, sy - half, HANDLE_SIZE, HANDLE_SIZE);
    g2.setColor(new Color(29, 100, 177));
    g2.setStroke(new BasicStroke(1.7f));
    g2.drawRect(sx - half, sy - half, HANDLE_SIZE, HANDLE_SIZE);
  }

  private void drawInProgress(Graphics2D g2) {
    if (mode != Mode.DRAW || drawVertices.isEmpty()) return;
    g2.setColor(new Color(200, 60, 60));
    g2.setStroke(new BasicStroke(2f));
    for (int i = 0; i < drawVertices.size() - 1; i++) {
      double[] a = drawVertices.get(i);
      double[] b = drawVertices.get(i + 1);
      g2.drawLine(worldToScreenX(a[0]), worldToScreenY(a[1]),
          worldToScreenX(b[0]), worldToScreenY(b[1]));
    }
    for (double[] vertex : drawVertices) {
      g2.fillOval(worldToScreenX(vertex[0]) - 3,
          worldToScreenY(vertex[1]) - 3, 7, 7);
    }
  }

  private void drawLegend(Graphics2D g2) {
    int x = 12;
    int y = 14;
    g2.setFont(getFont().deriveFont(Font.PLAIN, 11f));
    for (FacilityCategory category : FacilityCategory.values()) {
      g2.setColor(category.drawColor());
      g2.fillRect(x, y, 14, 10);
      g2.setColor(Color.DARK_GRAY);
      g2.drawRect(x, y, 14, 10);
      g2.drawString(category.label(), x + 20, y + 10);
      y += 16;
    }
  }

  private void drawModeBanner(Graphics2D g2) {
    String message;
    if (mode == Mode.DRAW) {
      message = "Draw " + drawCategory.label()
          + ": click vertices, right-click to finish, Esc to cancel";
    } else if (selected != null) {
      message = selected.getCategory().geometryKind() == GeometryKind.POLYGON
          ? "Selected: drag shape to move; drag blue corners to resize"
          : "Selected: drag line to move; drag blue squares to edit vertices";
    } else {
      message = "Select: click a facility; drag to move; mouse wheel to zoom";
    }
    g2.setFont(getFont().deriveFont(Font.PLAIN, 11f));
    int width = g2.getFontMetrics().stringWidth(message) + 12;
    int x = Math.max(10, getWidth() - width - 10);
    int y = 10;
    g2.setColor(new Color(255, 255, 255, 220));
    g2.fillRoundRect(x, y, width, 20, 8, 8);
    g2.setColor(Color.DARK_GRAY);
    g2.drawRoundRect(x, y, width, 20, 8, 8);
    g2.drawString(message, x + 6, y + 14);
  }

  /** When a filter is hiding facilities, show a small notice below the banner. */
  private void drawFilterIndicator(Graphics2D g2) {
    int hidden = hiddenCount();
    if (hidden <= 0) return;
    String message = "Filter active — " + hidden
        + (hidden == 1 ? " facility" : " facilities") + " hidden";
    g2.setFont(getFont().deriveFont(Font.PLAIN, 11f));
    int width = g2.getFontMetrics().stringWidth(message) + 12;
    int x = Math.max(10, getWidth() - width - 10);
    int y = 34;
    g2.setColor(new Color(250, 236, 210, 230));
    g2.fillRoundRect(x, y, width, 20, 8, 8);
    g2.setColor(new Color(150, 110, 40));
    g2.drawRoundRect(x, y, width, 20, 8, 8);
    g2.drawString(message, x + 6, y + 14);
  }

  // ------------------------------------------------------------ Mouse input

  private void installMouseHandlers() {
    MouseAdapter mouse = new MouseAdapter() {
      @Override public void mousePressed(MouseEvent e) {
        requestFocusInWindow();
        if (SwingUtilities.isMiddleMouseButton(e)) {
          beginDrag(e, DragMode.PAN, -1);
          return;
        }
        if (mode == Mode.DRAW) {
          if (SwingUtilities.isRightMouseButton(e)) {
            finishDrawing();
          } else if (SwingUtilities.isLeftMouseButton(e)) {
            if (e.getClickCount() == 2) {
              finishDrawing();
            } else {
              drawVertices.add(new double[] {
                  screenToWorldX(e.getX()), screenToWorldY(e.getY())
              });
              repaint();
            }
          }
          return;
        }
        if (!SwingUtilities.isLeftMouseButton(e)) return;

        // Handles take priority over selecting/moving the underlying shape.
        int handle = hitHandle(e.getX(), e.getY());
        if (selected != null && handle >= 0) {
          DragMode kind = selected.getCategory().geometryKind() == GeometryKind.POLYGON
              ? DragMode.RESIZE_POLYGON : DragMode.MOVE_LINE_VERTEX;
          beginDrag(e, kind, handle);
          return;
        }

        Facility hit = pickAt(e.getX(), e.getY());
        setSelected(hit);
        if (hit != null) beginDrag(e, DragMode.MOVE, -1);
      }

      @Override public void mouseReleased(MouseEvent e) {
        if (geometryChanged && selected != null
            && (dragMode == DragMode.MOVE || dragMode == DragMode.RESIZE_POLYGON
                || dragMode == DragMode.MOVE_LINE_VERTEX)) {
          saveSelectedGeometry();
        }
        clearDrag();
      }

      @Override public void mouseWheelMoved(MouseWheelEvent e) {
        double factor = e.getPreciseWheelRotation() < 0 ? 1.1 : 0.9;
        double nextScale = Math.max(0.08, Math.min(6.0, scale * factor));
        double worldX = screenToWorldX(e.getX());
        double worldY = screenToWorldY(e.getY());
        scale = nextScale;
        originX = e.getX() - worldX * scale;
        originY = e.getY() + worldY * scale;
        repaint();
      }
    };

    MouseMotionAdapter motion = new MouseMotionAdapter() {
      @Override public void mouseDragged(MouseEvent e) {
        if (dragLast == null) return;
        if (dragMode == DragMode.PAN) {
          originX += e.getX() - dragLast.x;
          originY += e.getY() - dragLast.y;
          dragLast = e.getPoint();
          repaint();
          return;
        }
        if (selected == null) return;

        if (dragMode == DragMode.MOVE) {
          double dx = (e.getX() - dragLast.x) / scale;
          double dy = -(e.getY() - dragLast.y) / scale;
          if (dx != 0 || dy != 0) {
            translate(selected, dx, dy);
            geometryChanged = true;
          }
        } else if (dragMode == DragMode.RESIZE_POLYGON) {
          resizePolygon(screenToWorldX(e.getX()), screenToWorldY(e.getY()));
          geometryChanged = true;
        } else if (dragMode == DragMode.MOVE_LINE_VERTEX) {
          double[] updated = originalCoordinates.clone();
          updated[2 * activeHandle] = screenToWorldX(e.getX());
          updated[2 * activeHandle + 1] = screenToWorldY(e.getY());
          selected.setCoordinates(updated);
          geometryChanged = true;
        }
        dragLast = e.getPoint();
        repaint();
      }
    };

    addMouseListener(mouse);
    addMouseMotionListener(motion);
    addMouseWheelListener(mouse);

    getInputMap(WHEN_FOCUSED).put(
        javax.swing.KeyStroke.getKeyStroke("ESCAPE"), "cancelDrawing");
    getActionMap().put("cancelDrawing", new javax.swing.AbstractAction() {
      @Override public void actionPerformed(java.awt.event.ActionEvent e) {
        if (mode == Mode.DRAW) enterSelectMode();
      }
    });
    getInputMap(WHEN_FOCUSED).put(
        javax.swing.KeyStroke.getKeyStroke("DELETE"), "deleteSelected");
    getActionMap().put("deleteSelected", new javax.swing.AbstractAction() {
      @Override public void actionPerformed(java.awt.event.ActionEvent e) {
        if (mode == Mode.SELECT) deleteSelected();
      }
    });
  }

  private void beginDrag(MouseEvent e, DragMode kind, int handle) {
    dragLast = e.getPoint();
    dragMode = kind;
    activeHandle = handle;
    geometryChanged = false;
    if (selected != null
        && (kind == DragMode.RESIZE_POLYGON || kind == DragMode.MOVE_LINE_VERTEX)) {
      originalCoordinates = selected.getCoordinates().clone();
      if (kind == DragMode.RESIZE_POLYGON) originalBounds = bounds(originalCoordinates);
    }
  }

  private void clearDrag() {
    dragLast = null;
    dragMode = DragMode.NONE;
    activeHandle = -1;
    originalCoordinates = null;
    originalBounds = null;
    geometryChanged = false;
  }

  private void saveSelectedGeometry() {
    try (Connection connection = ConnectionManager.borrow()) {
      dao.save(connection, selected);
    } catch (SQLException | IllegalArgumentException ex) {
      showError("Could not save edited geometry. Reloading map.\n" + ex.getMessage());
      reload();
    }
  }

  /** Returns a polygon corner index or a walkway vertex index. */
  private int hitHandle(int sx, int sy) {
    if (selected == null || mode != Mode.SELECT) return -1;
    double[] coords = selected.getCoordinates();
    if (selected.getCategory().geometryKind() == GeometryKind.POLYGON) {
      double[] b = bounds(coords);
      for (int i = 0; i < 4; i++) {
        double[] xy = polygonHandle(b, i);
        if (nearHandle(sx, sy, worldToScreenX(xy[0]), worldToScreenY(xy[1]))) {
          return i;
        }
      }
    } else {
      for (int i = 0; i < coords.length; i += 2) {
        if (nearHandle(sx, sy, worldToScreenX(coords[i]),
                       worldToScreenY(coords[i + 1]))) {
          return i / 2;
        }
      }
    }
    return -1;
  }

  private static boolean nearHandle(int sx, int sy, int hx, int hy) {
    return Math.abs(sx - hx) <= HANDLE_HIT_RADIUS
        && Math.abs(sy - hy) <= HANDLE_HIT_RADIUS;
  }

  /** Resize from the original polygon bounds, keeping the opposite corner fixed. */
  private void resizePolygon(double mouseWorldX, double mouseWorldY) {
    double minX = originalBounds[0];
    double minY = originalBounds[1];
    double maxX = originalBounds[2];
    double maxY = originalBounds[3];
    double newMinX = minX;
    double newMinY = minY;
    double newMaxX = maxX;
    double newMaxY = maxY;

    switch (activeHandle) {
      case 0: // Northwest
        newMinX = Math.min(mouseWorldX, maxX - MIN_POLYGON_SIZE);
        newMaxY = Math.max(mouseWorldY, minY + MIN_POLYGON_SIZE);
        break;
      case 1: // Northeast
        newMaxX = Math.max(mouseWorldX, minX + MIN_POLYGON_SIZE);
        newMaxY = Math.max(mouseWorldY, minY + MIN_POLYGON_SIZE);
        break;
      case 2: // Southeast
        newMaxX = Math.max(mouseWorldX, minX + MIN_POLYGON_SIZE);
        newMinY = Math.min(mouseWorldY, maxY - MIN_POLYGON_SIZE);
        break;
      case 3: // Southwest
        newMinX = Math.min(mouseWorldX, maxX - MIN_POLYGON_SIZE);
        newMinY = Math.min(mouseWorldY, maxY - MIN_POLYGON_SIZE);
        break;
      default:
        return;
    }

    double oldWidth = maxX - minX;
    double oldHeight = maxY - minY;
    if (oldWidth < 0.000001 || oldHeight < 0.000001) return;
    double xFactor = (newMaxX - newMinX) / oldWidth;
    double yFactor = (newMaxY - newMinY) / oldHeight;
    double[] resized = originalCoordinates.clone();
    for (int i = 0; i < resized.length; i += 2) {
      resized[i] = newMinX + (originalCoordinates[i] - minX) * xFactor;
      resized[i + 1] = newMinY + (originalCoordinates[i + 1] - minY) * yFactor;
    }
    selected.setCoordinates(resized);
  }

  // ------------------------------------------------------------ Drawing / selection

  private void finishDrawing() {
    if (drawCategory == null) return;
    int required = drawCategory.geometryKind() == GeometryKind.LINE ? 2 : 3;
    if (drawVertices.size() < required) {
      showError("Need at least " + required + " vertices.");
      return;
    }
    String name = JOptionPane.showInputDialog(this,
        "Name for the new " + drawCategory.label() + ":",
        "New " + drawCategory.label(), JOptionPane.PLAIN_MESSAGE);
    if (name == null || name.trim().isEmpty()) {
      enterSelectMode();
      return;
    }
    double[] coords = new double[drawVertices.size() * 2];
    for (int i = 0; i < drawVertices.size(); i++) {
      coords[2 * i] = drawVertices.get(i)[0];
      coords[2 * i + 1] = drawVertices.get(i)[1];
    }
    Facility newFacility = new Facility(drawCategory, name.trim(), coords);
    try (Connection connection = ConnectionManager.borrow()) {
      dao.save(connection, newFacility);
    } catch (SQLException | IllegalArgumentException ex) {
      showError("Insert failed: " + ex.getMessage());
      enterSelectMode();
      return;
    }
    enterSelectMode();
    reload();
  }

  private Facility pickAt(int sx, int sy) {
    for (int i = facilities.size() - 1; i >= 0; i--) {
      Facility f = facilities.get(i);
      if (!isVisible(f)) continue;
      double[] coords = f.getCoordinates();
      if (f.getCategory().geometryKind() == GeometryKind.POLYGON) {
        if (toScreenPolygon(coords).contains(sx, sy)) return f;
      } else {
        for (int j = 0; j < coords.length - 2; j += 2) {
          if (pointNearSegment(sx, sy,
                  worldToScreenX(coords[j]), worldToScreenY(coords[j + 1]),
                  worldToScreenX(coords[j + 2]), worldToScreenY(coords[j + 3]),
                  6.0)) return f;
        }
      }
    }
    return null;
  }

  private static void translate(Facility f, double dx, double dy) {
    double[] coords = f.getCoordinates();
    for (int i = 0; i < coords.length; i += 2) {
      coords[i] += dx;
      coords[i + 1] += dy;
    }
  }

  private Polygon toScreenPolygon(double[] coords) {
    Polygon polygon = new Polygon();
    for (int i = 0; i < coords.length; i += 2) {
      polygon.addPoint(worldToScreenX(coords[i]), worldToScreenY(coords[i + 1]));
    }
    return polygon;
  }

  private static double[] bounds(double[] coords) {
    double minX = Double.POSITIVE_INFINITY;
    double minY = Double.POSITIVE_INFINITY;
    double maxX = Double.NEGATIVE_INFINITY;
    double maxY = Double.NEGATIVE_INFINITY;
    for (int i = 0; i < coords.length; i += 2) {
      minX = Math.min(minX, coords[i]);
      minY = Math.min(minY, coords[i + 1]);
      maxX = Math.max(maxX, coords[i]);
      maxY = Math.max(maxY, coords[i + 1]);
    }
    return new double[] { minX, minY, maxX, maxY };
  }

  /** Handle indices follow clockwise order, starting at NW. */
  private static double[] polygonHandle(double[] b, int index) {
    switch (index) {
      case 0: return new double[] { b[0], b[3] };
      case 1: return new double[] { b[2], b[3] };
      case 2: return new double[] { b[2], b[1] };
      case 3: return new double[] { b[0], b[1] };
      default: throw new IllegalArgumentException("Invalid resize handle");
    }
  }

  private static double[] centroid(double[] coords) {
    double sx = 0;
    double sy = 0;
    int count = coords.length / 2;
    for (int i = 0; i < coords.length; i += 2) {
      sx += coords[i];
      sy += coords[i + 1];
    }
    return new double[] { sx / count, sy / count };
  }

  private static boolean pointNearSegment(int px, int py,
      int x1, int y1, int x2, int y2, double tolerance) {
    double vx = x2 - x1;
    double vy = y2 - y1;
    double wx = px - x1;
    double wy = py - y1;
    double lengthSquared = vx * vx + vy * vy;
    if (lengthSquared == 0) return Math.hypot(wx, wy) <= tolerance;
    double t = Math.max(0, Math.min(1, (wx * vx + wy * vy) / lengthSquared));
    return Math.hypot(px - (x1 + t * vx), py - (y1 + t * vy)) <= tolerance;
  }

  private static Color withAlpha(Color c, int alpha) {
    return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
  }

  private int worldToScreenX(double x) { return (int) Math.round(originX + x * scale); }
  private int worldToScreenY(double y) { return (int) Math.round(originY - y * scale); }
  private double screenToWorldX(int x) { return (x - originX) / scale; }
  private double screenToWorldY(int y) { return (originY - y) / scale; }

  /** Fit the actual Oracle facilities, not a hard-coded 0..1000 campus. */
  private void initViewIfNeeded() {
    if (viewInitialised || getWidth() <= 0 || getHeight() <= 0) return;
    if (facilities.isEmpty()) return;

    double minX = Double.POSITIVE_INFINITY;
    double minY = Double.POSITIVE_INFINITY;
    double maxX = Double.NEGATIVE_INFINITY;
    double maxY = Double.NEGATIVE_INFINITY;
    for (Facility f : facilities) {
      double[] coords = f.getCoordinates();
      if (coords == null || coords.length < 2) continue;
      for (int i = 0; i + 1 < coords.length; i += 2) {
        if (!Double.isFinite(coords[i]) || !Double.isFinite(coords[i + 1])) continue;
        minX = Math.min(minX, coords[i]);
        maxX = Math.max(maxX, coords[i]);
        minY = Math.min(minY, coords[i + 1]);
        maxY = Math.max(maxY, coords[i + 1]);
      }
    }
    if (!Double.isFinite(minX)) return;

    double worldWidth = Math.max(1.0, maxX - minX);
    double worldHeight = Math.max(1.0, maxY - minY);
    double availableWidth = Math.max(1.0, getWidth() - 120.0);
    double availableHeight = Math.max(1.0, getHeight() - 130.0);

    scale = Math.min(6.0, Math.min(availableWidth / worldWidth,
        availableHeight / worldHeight));
    originX = getWidth() / 2.0 - (minX + maxX) / 2.0 * scale;
    originY = getHeight() / 2.0 + (minY + maxY) / 2.0 * scale;
    viewInitialised = true;
  }

  private void showError(String message) {
    JOptionPane.showMessageDialog(this, message, "CampusAtlas", JOptionPane.ERROR_MESSAGE);
  }
}
