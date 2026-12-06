
package dbs.oracle_project.dao;

import dbs.oracle_project.model.Facility;
import dbs.oracle_project.model.FacilityCategory;
import dbs.oracle_project.model.FacilityImage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import oracle.jdbc.OraclePreparedStatement;
import oracle.jdbc.OracleResultSet;
import oracle.ord.im.OrdImage;

/**
 * Database operations for CampusAtlas facility photographs.
 *
 * Supports:
 * - Listing photographs for a facility
 * - Loading image bytes
 * - Uploading images
 * - Replacing images
 * - Deleting images
 * - Content-based image similarity search
 *
 * Oracle image features are automatically cached during
 * uploads and replacements to improve similarity-search speed.
 */
public class FacilityImageDAO {

    // =========================================================
    // READ OPERATIONS
    // =========================================================

    /**
     * List all images associated with a facility.
     */
    public List<FacilityImage> listForFacility(
            Connection c,
            Facility f
    ) throws SQLException {

        String sql =
                "SELECT id, caption, uploaded_at " +
                "FROM facility_image " +
                "WHERE category = ? AND facility_id = ? " +
                "ORDER BY uploaded_at DESC, id DESC";

        try (PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, f.getCategory().code());
            ps.setLong(2, f.getId());

            try (ResultSet rs = ps.executeQuery()) {

                List<FacilityImage> images = new ArrayList<>();

                while (rs.next()) {

                    images.add(new FacilityImage(
                            rs.getLong("id"),
                            f.getCategory(),
                            f.getId(),
                            rs.getString("caption"),
                            rs.getTimestamp("uploaded_at")
                    ));
                }

                return images;
            }
        }
    }

    /**
     * Retrieve the original bytes of an image.
     */
    public byte[] loadBytes(
            Connection c,
            long imageId
    ) throws SQLException, IOException {

        String sql =
                "SELECT image FROM facility_image WHERE id = ?";

        try (PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setLong(1, imageId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    throw new SQLException(
                            "Image " + imageId + " not found"
                    );
                }

                OracleResultSet ors = (OracleResultSet) rs;

                OrdImage ordImage = (OrdImage) ors.getORAData(
                        1,
                        OrdImage.getORADataFactory()
                );

                if (ordImage == null) {
                    throw new SQLException(
                            "Image " + imageId + " has no content"
                    );
                }

                return ordImage.getDataInByteArray();
            }
        }
    }

    // =========================================================
    // IMAGE UPLOAD
    // =========================================================

    /**
     * Upload a new photograph.
     *
     * Image features are extracted and cached automatically.
     */
    public long upload(
            Connection c,
            Facility f,
            String caption,
            byte[] bytes
    ) throws SQLException, IOException {

        boolean previousAutoCommit = c.getAutoCommit();

        c.setAutoCommit(false);

        try {

            long newId = insertEmpty(c, f, caption);

            loadBytesIntoRow(c, newId, bytes);

            refreshFeatures(c, newId);

            c.commit();

            return newId;

        } catch (SQLException | IOException ex) {

            c.rollback();
            throw ex;

        } finally {

            c.setAutoCommit(previousAutoCommit);
        }
    }

    // =========================================================
    // IMAGE REPLACEMENT
    // =========================================================

    /**
     * Replace an existing image.
     *
     * Features are rebuilt and cached again.
     */
    public void replace(
            Connection c,
            long imageId,
            byte[] bytes
    ) throws SQLException, IOException {

        replace(c, imageId, bytes, true);
    }

    /**
     * Replace the stored image bytes, optionally re-extracting the
     * cached multimedia features.
     *
     * <p>Re-extraction ({@code SI_InitFeatures} and the four
     * {@code SI_*} signature columns) is the expensive part of a
     * replace: it re-decodes the image and recomputes the
     * content-based search features, which is several round-trips
     * and seconds of server work — painfully slow against a remote
     * campus server.
     *
     * <p>Pass {@code refreshFeatures = false} for operations that do
     * not meaningfully change the image content, such as a 90°
     * rotation, so only the image bytes are rewritten. The cached
     * features then keep describing the pre-rotation orientation
     * until the next upload or file replacement refreshes them;
     * content-based search still works, and for a right-angle
     * rotation the colour features are essentially unchanged.
     */
    public void replace(
            Connection c,
            long imageId,
            byte[] bytes,
            boolean refreshFeatures
    ) throws SQLException, IOException {

        boolean previousAutoCommit = c.getAutoCommit();

        c.setAutoCommit(false);

        try {

            loadBytesIntoRow(c, imageId, bytes);

            if (refreshFeatures) {
                refreshFeatures(c, imageId);
            }

            c.commit();

        } catch (SQLException | IOException ex) {

            c.rollback();
            throw ex;

        } finally {

            c.setAutoCommit(previousAutoCommit);
        }
    }

    // =========================================================
    // IMAGE DELETION
    // =========================================================

    /**
     * Delete an image by its ID.
     */
    public void delete(
            Connection c,
            long imageId
    ) throws SQLException {

        String sql =
                "DELETE FROM facility_image WHERE id = ?";

        try (PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setLong(1, imageId);

            ps.executeUpdate();
        }
    }

    // =========================================================
    // IMAGE SIMILARITY SEARCH
    // =========================================================

    /**
     * Search for images using Oracle multimedia features.
     *
     * Supported features:
     * - Average colour
     * - Colour histogram
     * - Positional colour
     * - Texture
     *
     * Smaller similarity scores indicate closer matches.
     *
     * Feature caching significantly improves performance
     * when images have been initialised with SI_InitFeatures().
     */
    public List<Scored> findSimilar(
            Connection c,
            long queryImageId,
            double wAC,
            double wCH,
            double wPC,
            double wTX
    ) throws SQLException {

        String sql =
                "SELECT dst.id, " +
                "dst.category, " +
                "dst.facility_id, " +
                "dst.caption, " +

                "SI_ScoreByFtrList(" +
                "new SI_FeatureList(" +
                "src.image_ac, ?, " +
                "src.image_ch, ?, " +
                "src.image_pc, ?, " +
                "src.image_tx, ?" +
                "), " +
                "dst.image_si" +
                ") AS similarity " +

                "FROM facility_image src, facility_image dst " +

                "WHERE src.id = ? " +
                "AND dst.id <> src.id " +
                "AND dst.image_si IS NOT NULL " +

                "ORDER BY similarity ASC";

        try (PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setDouble(1, wAC);
            ps.setDouble(2, wCH);
            ps.setDouble(3, wPC);
            ps.setDouble(4, wTX);
            ps.setLong(5, queryImageId);

            try (ResultSet rs = ps.executeQuery()) {

                List<Scored> results = new ArrayList<>();

                while (rs.next()) {

                    results.add(new Scored(
                            rs.getLong("id"),
                            FacilityCategory.fromCode(
                                    rs.getString("category")
                            ),
                            rs.getLong("facility_id"),
                            rs.getString("caption"),
                            rs.getDouble("similarity")
                    ));
                }

                return results;
            }
        }
    }

    // =========================================================
    // INTERNAL HELPER METHODS
    // =========================================================

    /**
     * Create an empty Oracle image record.
     */
    private long insertEmpty(
            Connection c,
            Facility f,
            String caption
    ) throws SQLException {

        String sql =
                "INSERT INTO facility_image " +
                "(category, facility_id, caption, image) " +
                "VALUES (?, ?, ?, ORDSYS.ORDImage.init())";

        try (PreparedStatement ps = c.prepareStatement(
                sql,
                new String[]{"id"}
        )) {

            ps.setString(1, f.getCategory().code());
            ps.setLong(2, f.getId());
            ps.setString(
                    3,
                    caption == null ? "" : caption
            );

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {

                if (!keys.next()) {
                    throw new SQLException(
                            "No ID returned from image insert"
                    );
                }

                return keys.getLong(1);
            }
        }
    }

    /**
     * Store image bytes inside an Oracle ORDImage object.
     */
    private void loadBytesIntoRow(
            Connection c,
            long imageId,
            byte[] bytes
    ) throws SQLException, IOException {

        OrdImage ordImage;

        String selectSql =
                "SELECT image FROM facility_image " +
                "WHERE id = ? FOR UPDATE";

        try (PreparedStatement sel =
                     c.prepareStatement(selectSql)) {

            sel.setLong(1, imageId);

            try (ResultSet rs = sel.executeQuery()) {

                if (!rs.next()) {
                    throw new SQLException(
                            "Image " + imageId + " not found"
                    );
                }

                OracleResultSet ors = (OracleResultSet) rs;

                ordImage = (OrdImage) ors.getORAData(
                        1,
                        OrdImage.getORADataFactory()
                );
            }
        }

        try (ByteArrayInputStream in =
                     new ByteArrayInputStream(bytes)) {

            ordImage.loadDataFromInputStream(in);
        }

        ordImage.setProperties();

        String updateSql =
                "UPDATE facility_image SET image = ? WHERE id = ?";

        try (PreparedStatement upd =
                     c.prepareStatement(updateSql)) {

            OraclePreparedStatement ops =
                    (OraclePreparedStatement) upd;

            ops.setORAData(1, ordImage);

            upd.setLong(2, imageId);

            upd.executeUpdate();
        }
    }

    // =========================================================
    // AUTOMATIC ORACLE FEATURE CACHING
    // =========================================================

    /**
     * Rebuild image features and enable Oracle feature caching.
     *
     * This method runs whenever a photograph is uploaded,
     * replaced or rotated.
     *
     * Steps:
     * 1. Rebuild SI_StillImage from the stored photograph.
     * 2. Call SI_InitFeatures() to cache its features.
     * 3. Save the updated SI_StillImage object.
     * 4. Refresh the four searchable feature columns.
     *
     * These steps run inside the caller's transaction.
     */
    private void refreshFeatures(
            Connection c,
            long imageId
    ) throws SQLException {

        // STEP 1: Rebuild SI_StillImage from the image bytes.

        String rebuildSql =
                "UPDATE facility_image p " +
                "SET p.image_si = " +
                "SI_StillImage(p.image.getContent()) " +
                "WHERE p.id = ?";

        try (PreparedStatement ps =
                     c.prepareStatement(rebuildSql)) {

            ps.setLong(1, imageId);

            ps.executeUpdate();
        }

        // STEP 2: Initialise and retain the image feature cache.

        String cacheSql =
                "DECLARE " +
                "v_image ORDSYS.SI_StillImage; " +
                "BEGIN " +

                "SELECT image_si INTO v_image " +
                "FROM facility_image " +
                "WHERE id = ? FOR UPDATE; " +

                "v_image.SI_InitFeatures(); " +

                "UPDATE facility_image " +
                "SET image_si = v_image " +
                "WHERE id = ?; " +

                "END;";

        try (PreparedStatement ps =
                     c.prepareStatement(cacheSql)) {

            ps.setLong(1, imageId);
            ps.setLong(2, imageId);

            ps.executeUpdate();
        }

        // STEP 3: Refresh searchable feature columns.

        String featuresSql =
                "UPDATE facility_image SET " +
                "image_ac = SI_AverageColor(image_si), " +
                "image_ch = SI_ColorHistogram(image_si), " +
                "image_pc = SI_PositionalColor(image_si), " +
                "image_tx = SI_Texture(image_si) " +
                "WHERE id = ?";

        try (PreparedStatement ps =
                     c.prepareStatement(featuresSql)) {

            ps.setLong(1, imageId);

            ps.executeUpdate();
        }
    }

    // =========================================================
    // SIMILARITY SEARCH RESULT MODEL
    // =========================================================

    /**
     * Represents one similarity-search result.
     */
    public static final class Scored {

        public final long id;
        public final FacilityCategory category;
        public final long facilityId;
        public final String caption;
        public final double similarity;

        public Scored(
                long id,
                FacilityCategory category,
                long facilityId,
                String caption,
                double similarity
        ) {

            this.id = id;
            this.category = category;
            this.facilityId = facilityId;
            this.caption = caption;
            this.similarity = similarity;
        }
    }
}
