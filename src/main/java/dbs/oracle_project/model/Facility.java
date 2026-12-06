package dbs.oracle_project.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * In-memory representation of a facility row. Geometry is kept as a flat
 * array of coordinates ({@code x0, y0, x1, y1, ...}) because that is what the
 * drawing code and the WKT formatter both want. A polygon's ring is expected
 * to be closed (first point repeated at the end).
 *
 * <p>Category-specific attributes (parking {@code capacity}, walkway
 * {@code path_type}, building {@code use_type}/{@code description}/{@code
 * status}, green-space {@code managed}) are held in a simple string map keyed
 * by column name, so the model stays category-agnostic. See
 * {@link FacilityCategory#attributeColumns()}.
 */
public final class Facility {

  private Long id; // null for a facility not yet inserted
  private final FacilityCategory category;
  private String name;
  private double[] coordinates;
  private final Map<String, String> attributes = new LinkedHashMap<>();

  public Facility(FacilityCategory category, String name, double[] coordinates) {
    this(null, category, name, coordinates);
  }

  public Facility(Long id, FacilityCategory category, String name, double[] coordinates) {
    this.id = id;
    this.category = category;
    this.name = name;
    this.coordinates = coordinates;
  }

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public FacilityCategory getCategory() { return category; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }

  public double[] getCoordinates() { return coordinates; }
  public void setCoordinates(double[] coordinates) { this.coordinates = coordinates; }

  /** Live attribute map (column name -> value); never null. */
  public Map<String, String> getAttributes() { return attributes; }

  /** Attribute value for {@code column}, or null if unset. */
  public String getAttribute(String column) { return attributes.get(column); }

  /** Set (or, with a null/blank value, clear) an attribute. */
  public void setAttribute(String column, String value) {
    if (value == null || value.trim().isEmpty()) {
      attributes.remove(column);
    } else {
      attributes.put(column, value.trim());
    }
  }

  @Override
  public String toString() {
    return category.label() + " #" + id + " " + name;
  }
}
