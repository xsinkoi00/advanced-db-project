package dbs.oracle_project.ui;

import dbs.oracle_project.model.Facility;
import dbs.oracle_project.model.FacilityCategory;

import java.awt.BorderLayout;
import java.awt.Frame;
import java.awt.GridLayout;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Predicate;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;

/**
 * CampusAtlas — map filter. Lets the user show/hide facilities by category and
 * by category-specific attributes. Applying builds a {@link Predicate} that is
 * handed to {@link MapPanel#setFilter}; non-matching facilities are hidden from
 * the map and cannot be selected until the filter is cleared.
 */
public final class FilterDialog extends JDialog {

  private static final String ANY = "Any";

  private final MapPanel mapPanel;

  private final Map<FacilityCategory, JCheckBox> categoryBoxes =
      new EnumMap<>(FacilityCategory.class);

  private final JComboBox<String> buildingStatus =
      new JComboBox<>(new String[] {ANY, "ACTIVE", "CLOSED", "UNDER_CONSTRUCTION"});
  private final JTextField parkingMinCapacity = new JTextField(6);
  private final JRadioButton surfaceAny = new JRadioButton("Any", true);
  private final JRadioButton surfacePaved = new JRadioButton("Paved");
  private final JRadioButton surfaceUnpaved = new JRadioButton("Unpaved");
  private final JComboBox<String> greenManaged =
      new JComboBox<>(new String[] {ANY, "Yes", "No"});

  public FilterDialog(Frame owner, MapPanel mapPanel) {
    super(owner, "Filter facilities", true);
    this.mapPanel = mapPanel;
    buildUi();
    pack();
    setLocationRelativeTo(owner);
  }

  private void buildUi() {
    setLayout(new BorderLayout(8, 8));

    JPanel body = new JPanel();
    body.setLayout(new javax.swing.BoxLayout(body, javax.swing.BoxLayout.Y_AXIS));
    body.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));

    // --- Categories ---
    JPanel cats = new JPanel(new GridLayout(0, 2, 6, 2));
    cats.setBorder(BorderFactory.createTitledBorder("Show categories"));
    for (FacilityCategory cat : FacilityCategory.values()) {
      JCheckBox box = new JCheckBox(cat.label(), true);
      categoryBoxes.put(cat, box);
      cats.add(box);
    }
    body.add(cats);
    body.add(javax.swing.Box.createVerticalStrut(8));

    // --- Attributes ---
    JPanel attrs = new JPanel(new GridLayout(0, 2, 6, 6));
    attrs.setBorder(BorderFactory.createTitledBorder("Attribute filters"));

    attrs.add(new JLabel("Building status:"));
    attrs.add(buildingStatus);

    attrs.add(new JLabel("Parking capacity at least:"));
    attrs.add(parkingMinCapacity);

    ButtonGroup surfaceGroup = new ButtonGroup();
    surfaceGroup.add(surfaceAny);
    surfaceGroup.add(surfacePaved);
    surfaceGroup.add(surfaceUnpaved);
    JPanel surfacePanel = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
    surfacePanel.add(surfaceAny);
    surfacePanel.add(surfacePaved);
    surfacePanel.add(surfaceUnpaved);
    attrs.add(new JLabel("Walkway surface:"));
    attrs.add(surfacePanel);

    attrs.add(new JLabel("Green space managed:"));
    attrs.add(greenManaged);

    body.add(attrs);

    JLabel hint = new JLabel("<html><i>Attribute filters only affect their own "
        + "category. Leave capacity blank for no minimum.</i></html>");
    hint.setForeground(new java.awt.Color(110, 110, 110));
    hint.setBorder(BorderFactory.createEmptyBorder(8, 2, 0, 2));
    body.add(hint);

    add(body, BorderLayout.CENTER);

    // --- Buttons ---
    JPanel buttons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT));
    JButton showAll = new JButton("Show all");
    showAll.addActionListener(e -> onShowAll());
    JButton cancel = new JButton("Cancel");
    cancel.addActionListener(e -> dispose());
    JButton apply = new JButton("Apply");
    apply.addActionListener(e -> onApply());
    buttons.add(showAll);
    buttons.add(cancel);
    buttons.add(apply);
    getRootPane().setDefaultButton(apply);
    add(buttons, BorderLayout.SOUTH);
  }

  private void onShowAll() {
    mapPanel.clearFilter();
    dispose();
  }

  private void onApply() {
    // Snapshot the control values into finals for the predicate.
    final EnumMap<FacilityCategory, Boolean> show =
        new EnumMap<>(FacilityCategory.class);
    boolean anyCategory = false;
    for (FacilityCategory cat : FacilityCategory.values()) {
      boolean on = categoryBoxes.get(cat).isSelected();
      show.put(cat, on);
      anyCategory |= on;
    }
    if (!anyCategory) {
      JOptionPane.showMessageDialog(this,
          "Select at least one category to show.", "CampusAtlas",
          JOptionPane.WARNING_MESSAGE);
      return;
    }

    final String statusFilter = (String) buildingStatus.getSelectedItem();

    final long minCapacity;
    String capText = parkingMinCapacity.getText().trim();
    if (capText.isEmpty()) {
      minCapacity = 0;
    } else {
      try {
        minCapacity = Long.parseLong(capText);
      } catch (NumberFormatException ex) {
        error("Minimum capacity must be a whole number.");
        return;
      }
      if (minCapacity < 0) {
        error("Minimum capacity cannot be negative.");
        return;
      }
    }

    final int surface = surfacePaved.isSelected() ? 1
        : surfaceUnpaved.isSelected() ? 2 : 0; // 0 = any, 1 = paved, 2 = unpaved
    final String managedFilter = (String) greenManaged.getSelectedItem();

    Predicate<Facility> predicate = f -> {
      FacilityCategory cat = f.getCategory();
      if (!show.get(cat)) return false;

      switch (cat) {
        case BUILDING:
          if (!ANY.equals(statusFilter)
              && !statusFilter.equalsIgnoreCase(f.getAttribute("status"))) {
            return false;
          }
          break;
        case PARKING_AREA:
          if (minCapacity > 0) {
            String cap = f.getAttribute("capacity");
            if (cap == null) return false;
            try {
              if (Long.parseLong(cap.trim()) < minCapacity) return false;
            } catch (NumberFormatException ex) {
              return false;
            }
          }
          break;
        case WALKWAY:
          if (surface != 0) {
            boolean paved = "PAVED".equalsIgnoreCase(f.getAttribute("path_type"));
            if (surface == 1 && !paved) return false;
            if (surface == 2 && paved) return false;
          }
          break;
        case GREEN_SPACE:
          if (!ANY.equals(managedFilter)) {
            boolean isManaged = !"N".equalsIgnoreCase(f.getAttribute("managed"));
            if ("Yes".equals(managedFilter) && !isManaged) return false;
            if ("No".equals(managedFilter) && isManaged) return false;
          }
          break;
        default:
          break;
      }
      return true;
    };

    mapPanel.setFilter(predicate);
    dispose();
  }

  private void error(String message) {
    JOptionPane.showMessageDialog(this, message, "CampusAtlas",
        JOptionPane.ERROR_MESSAGE);
  }
}
