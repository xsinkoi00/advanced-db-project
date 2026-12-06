package dbs.oracle_project.ui;

import dbs.oracle_project.dao.FacilityImageDAO;
import dbs.oracle_project.db.ConnectionManager;
import dbs.oracle_project.model.Facility;
import dbs.oracle_project.model.FacilityCategory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Import the eight source-controlled demonstration photographs to a freshly
 * initialised CampusAtlas database. Existing image records are NEVER changed.
 *
 * Idempotence: if the target facility has one or more images, we skip it.
 * The remaining ninth photograph in the current team database is an extra
 * Science Hall image, not required for a clean demonstration import.
 */
public final class DemoImageImporter {

  private DemoImageImporter() {}

  private static final class Demo {
    final String filename;
    final FacilityCategory category;
    final String facilityName;
    final String caption;

    Demo(String filename, FacilityCategory category, String facilityName, String caption) {
      this.filename = filename;
      this.category = category;
      this.facilityName = facilityName;
      this.caption = caption;
    }
  }

  private static final Demo[] PHOTOS = {
      new Demo("CampusAtlas_Main_Library_Test.jpg", FacilityCategory.BUILDING,
          "Main Library", "Main Library - demonstration photograph"),
      new Demo("CampusAtlas_Science_Hall_Test.jpg", FacilityCategory.BUILDING,
          "Science Hall", "Science Hall - demonstration photograph"),
      new Demo("CampusAtlas_Administration_Building.jpg", FacilityCategory.BUILDING,
          "Administration", "Administration building - demonstration photograph"),
      new Demo("CampusAtlas_Cafeteria.png", FacilityCategory.BUILDING,
          "Cafeteria", "Campus Cafeteria - demonstration photograph"),
      new Demo("CampusAtlas_North_Parking_Lot.jpg", FacilityCategory.PARKING_AREA,
          "North Parking Lot", "North Parking Lot - demonstration photograph"),
      new Demo("CampusAtlas_Main_Pedestrian_Path.jpg", FacilityCategory.WALKWAY,
          "Main Pedestrian Path", "Main Pedestrian Path - demonstration photograph"),
      new Demo("CampusAtlas_Central_Lawn.jpg", FacilityCategory.GREEN_SPACE,
          "Central Lawn", "Central Lawn - demonstration photograph"),
      // Deliberately match the existing sample_data.sql name, including its typo.
      new Demo("CampusAtlas_Main_Pond.jpg", FacilityCategory.WATER_AREA,
          "Main poind", "Main Pond - demonstration photograph")
  };

  public static final class Summary {
    public final int imported;
    public final int skipped;
    public final int total;

    Summary(int imported, int skipped, int total) {
      this.imported = imported;
      this.skipped = skipped;
      this.total = total;
    }

    @Override public String toString() {
      return "Imported " + imported + " photographs; skipped " + skipped
          + " facilities that already had images. Total mapped: " + total + ".";
    }
  }

  public static Summary importFrom(File directory) throws SQLException, IOException {
    if (directory == null || !directory.isDirectory()) {
      throw new IOException("Select the demo_images folder in the project.");
    }

    // Validate the entire source-photo set before writing to Oracle.
    for (Demo demo : PHOTOS) {
      File source = new File(directory, demo.filename);
      if (!source.isFile() || !source.canRead()) {
        throw new IOException("Missing/unreadable demo image: " + source.getAbsolutePath());
      }
    }

    int imported = 0;
    int skipped = 0;
    FacilityImageDAO dao = new FacilityImageDAO();

    try (Connection c = ConnectionManager.borrow()) {
      // Verify every target facility exists before beginning any upload.
      long[] ids = new long[PHOTOS.length];
      for (int i = 0; i < PHOTOS.length; i++) {
        Demo demo = PHOTOS[i];
        ids[i] = findFacilityId(c, demo);
      }

      for (int i = 0; i < PHOTOS.length; i++) {
        Demo demo = PHOTOS[i];
        long facilityId = ids[i];
        if (hasImage(c, demo, facilityId)) {
          skipped++;
          continue;
        }
        byte[] bytes = Files.readAllBytes(new File(directory, demo.filename).toPath());
        Facility f = new Facility(Long.valueOf(facilityId), demo.category,
            demo.facilityName, new double[0]);
        dao.upload(c, f, demo.caption, bytes);
        imported++;
      }
    }

    return new Summary(imported, skipped, PHOTOS.length);
  }

  private static long findFacilityId(Connection c, Demo demo) throws SQLException {
    // tableName() comes only from the fixed Java enum, never user input.
    String sql = "SELECT id FROM " + demo.category.tableName()
        + " WHERE LOWER(TRIM(name)) = LOWER(TRIM(?))";
    try (PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, demo.facilityName);
      try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) {
          throw new SQLException("Facility missing: " + demo.category.code() + " / "
              + demo.facilityName + ". Load the supplied sample facilities first.");
        }
        long id = rs.getLong(1);
        if (rs.next()) {
          throw new SQLException("Multiple facilities match: " + demo.facilityName);
        }
        return id;
      }
    }
  }

  private static boolean hasImage(Connection c, Demo demo, long id) throws SQLException {
    try (PreparedStatement ps = c.prepareStatement(
        "SELECT COUNT(*) FROM facility_image WHERE category = ? AND facility_id = ?")) {
      ps.setString(1, demo.category.code());
      ps.setLong(2, id);
      try (ResultSet rs = ps.executeQuery()) {
        rs.next();
        return rs.getInt(1) > 0;
      }
    }
  }
}
