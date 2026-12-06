package dbs.oracle_project.dao;

import dbs.oracle_project.model.Facility;
import dbs.oracle_project.model.FacilityCategory;
import dbs.oracle_project.util.WktGeometry;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reads and writes facility rows across all five category tables, dispatching
 * on {@link FacilityCategory#tableName()}. Geometry travels as a WKT string via
 * {@code SDO_UTIL.TO_WKTGEOMETRY} / {@code SDO_UTIL.FROM_WKTGEOMETRY}.
 */
public class FacilityDAO {

  /** All facilities across all five tables, each row carrying its category. */
  public List<Facility> listAll(Connection c) throws SQLException {
    List<Facility> out = new ArrayList<>();
    for (FacilityCategory cat : FacilityCategory.values()) {
      out.addAll(listByCategory(c, cat));
    }
    return out;
  }

  public List<Facility> listByCategory(Connection c, FacilityCategory cat) throws SQLException {
    List<String> attrs = cat.attributeColumns();
    StringBuilder cols = new StringBuilder("id, name");
    for (String a : attrs) cols.append(", ").append(a);
    cols.append(", SDO_UTIL.TO_WKTGEOMETRY(geom) AS wkt");
    String sql = "SELECT " + cols + " FROM " + cat.tableName();
    List<Facility> rows = new ArrayList<>();
    try (PreparedStatement ps = c.prepareStatement(sql);
        ResultSet rs = ps.executeQuery()) {
      while (rs.next()) {
        long id = rs.getLong("id");
        String name = rs.getString("name");
        String wkt = rs.getString("wkt");
        double[] coords = WktGeometry.parse(wkt);
        Facility f = new Facility(id, cat, name, coords);
        for (String a : attrs) f.setAttribute(a, rs.getString(a));
        rows.add(f);
      }
    }
    return rows;
  }

  /** Insert if {@link Facility#getId()} is null, otherwise update. */
  public void save(Connection c, Facility f) throws SQLException {
    double[] coords = WktGeometry.closeRingIfNeeded(f.getCategory().geometryKind(), f.getCoordinates());
    f.setCoordinates(coords);
    String wkt = WktGeometry.format(f.getCategory().geometryKind(), coords);
    if (f.getId() == null) {
      insert(c, f, wkt);
    } else {
      update(c, f, wkt);
    }
  }

  private void insert(Connection c, Facility f, String wkt) throws SQLException {
    // Only include attribute columns that have a value, so NOT NULL columns
    // with defaults (building status, green-space managed) fall back to their
    // default for a freshly drawn facility.
    List<String> incl = new ArrayList<>();
    for (String col : f.getCategory().attributeColumns()) {
      if (!isBlank(f.getAttribute(col))) incl.add(col);
    }
    StringBuilder cols = new StringBuilder("name");
    StringBuilder vals = new StringBuilder("?");
    for (String col : incl) {
      cols.append(", ").append(col);
      vals.append(", ?");
    }
    cols.append(", geom");
    vals.append(", SDO_UTIL.FROM_WKTGEOMETRY(?)");
    String sql = "INSERT INTO " + f.getCategory().tableName()
        + " (" + cols + ") VALUES (" + vals + ")";
    try (PreparedStatement ps = c.prepareStatement(sql, new String[] {"id"})) {
      int i = 1;
      ps.setString(i++, f.getName());
      for (String col : incl) bindAttr(ps, i++, col, f.getAttribute(col));
      ps.setString(i, wkt);
      ps.executeUpdate();
      try (ResultSet keys = ps.getGeneratedKeys()) {
        if (keys.next()) f.setId(keys.getLong(1));
      }
    }
  }

  private void update(Connection c, Facility f, String wkt) throws SQLException {
    // Include each attribute column so edits persist. Nullable columns may be
    // cleared (set to NULL); NOT NULL columns (status, managed) are left
    // untouched when blank rather than violating the constraint.
    List<String> incl = new ArrayList<>();
    for (String col : f.getCategory().attributeColumns()) {
      if (isBlank(f.getAttribute(col)) && REQUIRED.contains(col)) continue;
      incl.add(col);
    }
    StringBuilder set = new StringBuilder("name = ?");
    for (String col : incl) set.append(", ").append(col).append(" = ?");
    set.append(", geom = SDO_UTIL.FROM_WKTGEOMETRY(?)");
    String sql = "UPDATE " + f.getCategory().tableName()
        + " SET " + set + " WHERE id = ?";
    try (PreparedStatement ps = c.prepareStatement(sql)) {
      int i = 1;
      ps.setString(i++, f.getName());
      for (String col : incl) bindAttr(ps, i++, col, f.getAttribute(col));
      ps.setString(i++, wkt);
      ps.setLong(i, f.getId());
      ps.executeUpdate();
    }
  }

  /** NOT NULL attribute columns (with DB defaults) that must never be nulled. */
  private static final Set<String> REQUIRED =
      new HashSet<>(Arrays.asList("status", "managed"));

  private static boolean isBlank(String s) {
    return s == null || s.trim().isEmpty();
  }

  /** Bind one attribute value, using the right JDBC type for NUMBER columns. */
  private static void bindAttr(PreparedStatement ps, int idx, String col, String val)
      throws SQLException {
    if ("capacity".equals(col)) {
      if (isBlank(val)) ps.setNull(idx, Types.NUMERIC);
      else ps.setLong(idx, Long.parseLong(val.trim()));
    } else {
      if (isBlank(val)) ps.setNull(idx, Types.VARCHAR);
      else ps.setString(idx, val.trim());
    }
  }

  public void delete(Connection c, Facility f) throws SQLException {
    if (f.getId() == null) return;
    String sql = "DELETE FROM " + f.getCategory().tableName() + " WHERE id = ?";
    try (PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setLong(1, f.getId());
      ps.executeUpdate();
    }
  }
}
