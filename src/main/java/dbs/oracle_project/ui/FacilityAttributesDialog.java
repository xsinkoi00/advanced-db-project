package dbs.oracle_project.ui;

import dbs.oracle_project.dao.FacilityDAO;
import dbs.oracle_project.db.ConnectionManager;
import dbs.oracle_project.model.Facility;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import java.sql.Connection;
import java.sql.SQLException;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * CampusAtlas — adaptive editor for a facility's category-specific attributes.
 *
 * <p>The fields shown depend on the selected facility's category:
 * <ul>
 *   <li>Parking area — capacity (non-negative integer, may be blank)</li>
 *   <li>Walkway — path type (Paved / Unpaved)</li>
 *   <li>Building — use type, description, status</li>
 *   <li>Green space — managed (Yes / No)</li>
 * </ul>
 * Water areas have no extra attributes, so the dialog is never opened for them.
 *
 * <p>On OK the values are written back into the {@link Facility} and persisted
 * through {@link FacilityDAO}. {@link #editAndSave} returns {@code true} when a
 * save succeeded so the caller can reload the map.
 */
public final class FacilityAttributesDialog extends JDialog {

  private static final String[] STATUS_VALUES =
      {"ACTIVE", "CLOSED", "UNDER_CONSTRUCTION"};

  private final Facility facility;
  private boolean saved = false;

  // Building
  private JTextField useTypeField;
  private JTextArea descriptionArea;
  private JComboBox<String> statusCombo;
  // Parking
  private JTextField capacityField;
  // Walkway
  private JRadioButton pavedRadio;
  private JRadioButton unpavedRadio;
  // Green space
  private JComboBox<String> managedCombo;

  private FacilityAttributesDialog(Frame owner, Facility facility) {
    super(owner, "Edit " + facility.getCategory().label().toLowerCase()
        + " details — " + facility.getName(), true);
    this.facility = facility;
    buildUi();
    pack();
    setMinimumSize(new Dimension(420, getHeight()));
    setLocationRelativeTo(owner);
  }

  /**
   * Show the editor for {@code facility} and, on OK, persist the changes.
   *
   * @return true if the user saved and the save succeeded
   */
  public static boolean editAndSave(Frame owner, Facility facility) {
    if (!facility.getCategory().hasAttributes()) return false;
    FacilityAttributesDialog d = new FacilityAttributesDialog(owner, facility);
    d.setVisible(true);
    return d.saved;
  }

  private void buildUi() {
    setLayout(new BorderLayout(8, 8));

    JPanel form = new JPanel(new GridBagLayout());
    form.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));

    GridBagConstraints c = new GridBagConstraints();
    c.insets = new Insets(5, 5, 5, 5);
    c.anchor = GridBagConstraints.WEST;
    c.fill = GridBagConstraints.HORIZONTAL;

    int row = 0;

    switch (facility.getCategory()) {
      case BUILDING:
        useTypeField = new JTextField(value("use_type"), 18);
        row = addRow(form, c, row, "Use type:", useTypeField);

        descriptionArea = new JTextArea(value("description"), 4, 18);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        JScrollPane descScroll = new JScrollPane(descriptionArea);
        descScroll.setPreferredSize(new Dimension(240, 80));
        row = addRow(form, c, row, "Description:", descScroll);

        statusCombo = new JComboBox<>(STATUS_VALUES);
        statusCombo.setSelectedItem(valueOr("status", "ACTIVE"));
        row = addRow(form, c, row, "Status:", statusCombo);
        break;

      case PARKING_AREA:
        capacityField = new JTextField(value("capacity"), 10);
        row = addRow(form, c, row, "Capacity:", capacityField);
        addHint(form, c, row++, "Whole number of spaces (0 or more). Leave blank if unknown.");
        break;

      case WALKWAY:
        pavedRadio = new JRadioButton("Paved");
        unpavedRadio = new JRadioButton("Unpaved");
        ButtonGroup group = new ButtonGroup();
        group.add(pavedRadio);
        group.add(unpavedRadio);
        if ("PAVED".equalsIgnoreCase(value("path_type"))) {
          pavedRadio.setSelected(true);
        } else {
          unpavedRadio.setSelected(true);
        }
        JPanel surface = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        surface.add(pavedRadio);
        surface.add(unpavedRadio);
        row = addRow(form, c, row, "Surface:", surface);
        break;

      case GREEN_SPACE:
        managedCombo = new JComboBox<>(new String[] {"Yes", "No"});
        managedCombo.setSelectedItem(
            "N".equalsIgnoreCase(value("managed")) ? "No" : "Yes");
        row = addRow(form, c, row, "Managed:", managedCombo);
        addHint(form, c, row++, "Whether the campus actively maintains this green space.");
        break;

      default:
        break;
    }

    add(form, BorderLayout.CENTER);

    JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
    JButton cancel = new JButton("Cancel");
    cancel.addActionListener(e -> dispose());
    JButton save = new JButton("Save");
    save.addActionListener(e -> onSave());
    buttons.add(cancel);
    buttons.add(save);
    getRootPane().setDefaultButton(save);
    add(buttons, BorderLayout.SOUTH);
  }

  private int addRow(JPanel form, GridBagConstraints c, int row,
      String label, JComponent field) {
    c.gridx = 0;
    c.gridy = row;
    c.weightx = 0;
    form.add(new JLabel(label), c);
    c.gridx = 1;
    c.weightx = 1;
    form.add(field, c);
    return row + 1;
  }

  private void addHint(JPanel form, GridBagConstraints c, int row, String text) {
    c.gridx = 1;
    c.gridy = row;
    c.weightx = 1;
    JLabel hint = new JLabel("<html><i>" + text + "</i></html>");
    hint.setForeground(new java.awt.Color(110, 110, 110));
    form.add(hint, c);
  }

  private String value(String column) {
    String v = facility.getAttribute(column);
    return v == null ? "" : v;
  }

  private String valueOr(String column, String fallback) {
    String v = facility.getAttribute(column);
    return (v == null || v.trim().isEmpty()) ? fallback : v.trim();
  }

  private void onSave() {
    switch (facility.getCategory()) {
      case BUILDING:
        facility.setAttribute("use_type", useTypeField.getText());
        facility.setAttribute("description", descriptionArea.getText());
        facility.setAttribute("status", (String) statusCombo.getSelectedItem());
        break;

      case PARKING_AREA:
        String cap = capacityField.getText().trim();
        if (!cap.isEmpty()) {
          long n;
          try {
            n = Long.parseLong(cap);
          } catch (NumberFormatException ex) {
            error("Capacity must be a whole number.");
            return;
          }
          if (n < 0) {
            error("Capacity cannot be negative.");
            return;
          }
        }
        facility.setAttribute("capacity", cap);
        break;

      case WALKWAY:
        facility.setAttribute("path_type", pavedRadio.isSelected() ? "PAVED" : "UNPAVED");
        break;

      case GREEN_SPACE:
        facility.setAttribute("managed",
            "No".equals(managedCombo.getSelectedItem()) ? "N" : "Y");
        break;

      default:
        break;
    }

    try (Connection conn = ConnectionManager.borrow()) {
      new FacilityDAO().save(conn, facility);
      saved = true;
      dispose();
    } catch (SQLException ex) {
      error("Could not save: " + ex.getMessage());
    }
  }

  private void error(String message) {
    JOptionPane.showMessageDialog(this, message, "CampusAtlas",
        JOptionPane.ERROR_MESSAGE);
  }
}
