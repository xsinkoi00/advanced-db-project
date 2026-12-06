
package dbs.oracle_project.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;

/**
 * CampusAtlas user guide.
 *
 * Provides instructions for connecting to Oracle,
 * managing spatial facilities, executing spatial queries,
 * and working with multimedia data.
 */
public class HelpWindow extends JDialog {

    public HelpWindow(Frame owner) {
        super(owner, "CampusAtlas - Help", false);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        JTabbedPane tabs = new JTabbedPane();

        tabs.addTab("Getting Started", section(
            "GETTING STARTED",
            "",
            "CampusAtlas is a desktop application for managing",
            "spatial and multimedia data stored in Oracle.",
            "",
            "CONNECT TO ORACLE",
            "",
            "1. Open File > Connect...",
            "2. Enter the Oracle host and port.",
            "3. Enter the database service name.",
            "4. Enter your Oracle username and password.",
            "5. Click Connect.",
            "",
            "The campus map loads after a successful connection.",
            "",
            "MAIN APPLICATION AREAS",
            "",
            "- Toolbar: select, draw and delete facilities.",
            "- Map: view and edit spatial objects.",
            "- Facility panel: rename facilities and manage images.",
            "- View menu: open spatial queries.",
            "- File menu: connect, reload data or exit.",
            "",
            "Use File > Reload from DB to refresh the map."
        ));

        tabs.addTab("Campus Map", section(
            "INTERACTIVE CAMPUS MAP",
            "",
            "FACILITY CATEGORIES",
            "",
            "- Building",
            "- Parking area",
            "- Walkway",
            "- Green space",
            "- Water area",
            "",
            "CREATE A FACILITY",
            "",
            "1. Click + Building or another category.",
            "2. Left-click on the map to add points.",
            "3. For polygons, draw at least three points.",
            "4. For walkways, draw at least two points.",
            "5. Right-click or double-click to finish.",
            "6. Enter a name and confirm.",
            "",
            "SELECT AND MOVE",
            "",
            "1. Click Select on the toolbar.",
            "2. Click the facility you want to edit.",
            "3. Drag the facility to move it.",
            "4. Release the mouse to save the change.",
            "",
            "RESIZE AND EDIT GEOMETRY",
            "",
            "1. Select the facility.",
            "2. Blue handles appear around the geometry.",
            "3. Drag a blue corner to resize a polygon.",
            "4. For walkways, drag a blue vertex handle.",
            "5. Release the mouse to save to Oracle.",
            "",
            "OTHER CONTROLS",
            "",
            "- Mouse wheel: zoom in or out.",
            "- Middle-button drag: pan the map.",
            "- Esc while drawing: cancel the drawing.",
            "- Delete selected: delete the selected facility.",
            "",
            "Deleting a facility requires confirmation."
        ));

        tabs.addTab("Spatial Queries", section(
            "SPATIAL DATABASE QUERIES",
            "",
            "Open View > Spatial queries...",
            "",
            "Available operations:",
            "",
            "1. SDO_RELATE",
            "   Find facilities that spatially interact",
            "   with the selected facility.",
            "",
            "2. SDO_WITHIN_DISTANCE",
            "   Find facilities within a chosen distance.",
            "",
            "3. SDO_NN",
            "   Find the nearest facilities.",
            "",
            "4. SDO_GEOM.SDO_AREA",
            "   Calculate the area of a polygon.",
            "",
            "5. SDO_GEOM.SDO_LENGTH",
            "   Calculate the length of a walkway.",
            "",
            "6. SDO_GEOM.SDO_DISTANCE",
            "   Calculate the distance between facilities.",
            "",
            "7. RANK BY AREA",
            "   Rank polygon facilities by calculated area.",
            "",
            "HOW TO RUN A QUERY",
            "",
            "1. Select a facility on the campus map",
            "   when the query requires one.",
            "2. Open View > Spatial queries...",
            "3. Choose the query type.",
            "4. Enter any requested parameters.",
            "5. Click Run.",
            "6. Examine the results.",
            "",
            "Use Clear highlight to remove highlighted",
            "query results from the campus map."
        ));

        tabs.addTab("Photographs", section(
            "MULTIMEDIA MANAGEMENT",
            "",
            "CampusAtlas stores facility photographs",
            "inside Oracle using ORDImage.",
            "",
            "OPEN THE IMAGE MANAGER",
            "",
            "1. Click Select.",
            "2. Select a facility on the map.",
            "3. Click Manage images...",
            "",
            "AVAILABLE OPERATIONS",
            "",
            "Add:",
            "Upload a photograph and optional caption.",
            "",
            "Replace:",
            "Replace the selected photograph with another file.",
            "",
            "Rotate:",
            "Rotate the image 90 degrees clockwise or",
            "counterclockwise and save the result.",
            "",
            "Export:",
            "Save the selected image to your computer.",
            "",
            "Delete:",
            "Remove the selected photograph from Oracle.",
            "",
            "Find similar:",
            "Search stored photographs by visual content.",
            "",
            "Supported image types include JPEG, PNG,",
            "GIF and BMP.",
            "",
            "Some database operations may take time.",
            "Avoid repeating an action before it finishes."
        ));

        tabs.addTab("Image Search", section(
            "CONTENT-BASED IMAGE SEARCH",
            "",
            "CampusAtlas uses Oracle Multimedia to compare",
            "photographs using extracted visual features.",
            "",
            "HOW TO SEARCH",
            "",
            "1. Select a facility on the map.",
            "2. Open Manage images...",
            "3. Select an existing photograph.",
            "4. Click Find similar...",
            "5. Adjust the feature weights if necessary.",
            "6. Click Search.",
            "",
            "FEATURE WEIGHTS",
            "",
            "Average colour:",
            "Compares the overall colours in photographs.",
            "",
            "Colour histogram:",
            "Compares the distribution of colours.",
            "",
            "Positional colour:",
            "Considers where colours appear in an image.",
            "",
            "Texture:",
            "Compares visual texture patterns.",
            "",
            "Use Normalise to balance the feature weights.",
            "",
            "RESULTS",
            "",
            "The application ranks results by similarity.",
            "Lower scores indicate closer visual matches.",
            "",
            "The status bar displays connection and query",
            "execution timings.",
            "",
            "Oracle image-feature caching helps reduce",
            "repeated feature extraction during comparisons."
        ));

        tabs.addTab("Safety & Notes", section(
            "IMPORTANT INFORMATION",
            "",
            "REINITIALISE SAMPLE DATA",
            "",
            "File > Reinitialise sample data deletes",
            "existing facilities and associated photographs",
            "before restoring the demonstration facilities.",
            "",
            "WARNING: This operation is destructive.",
            "",
            "Do not use it when the database contains",
            "photographs or facilities you need to preserve.",
            "",
            "DATABASE SCHEMA",
            "",
            "The schema/schema.sql script creates the",
            "database tables, indexes and triggers.",
            "",
            "It also contains DROP TABLE statements.",
            "Use it only when setting up a fresh schema",
            "or deliberately rebuilding the project.",
            "",
            "GEOMETRY",
            "",
            "The campus uses a fictional Cartesian map.",
            "Distances and areas are expressed in local",
            "coordinate units rather than geographic units.",
            "",
            "PLATFORM NOTES",
            "",
            "CampusAtlas was developed and tested on macOS.",
            "Windows and Linux compatibility should be",
            "verified in the target environment.",
            "",
            "PROJECT DOCUMENTATION",
            "",
            "For technical details, see the root README.md",
            "and the docs/ directory in the project.",
            "",
            "CampusAtlas - Advanced Databases (PDBe)",
            "FIT, Brno University of Technology"
        ));

        add(tabs, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());

        JLabel hint = new JLabel(
            "CampusAtlas - Spatial and Multimedia Database System"
        );

        hint.setBorder(
            BorderFactory.createEmptyBorder(8, 12, 8, 8)
        );

        bottom.add(hint, BorderLayout.CENTER);

        JButton close = new JButton("Close");

        close.addActionListener(e -> dispose());

        JPanel buttonPanel = new JPanel();
        buttonPanel.add(close);

        bottom.add(buttonPanel, BorderLayout.EAST);

        add(bottom, BorderLayout.SOUTH);

        setSize(new Dimension(780, 600));
        setMinimumSize(new Dimension(600, 450));
        setLocationRelativeTo(owner);
    }

    /**
     * Create a readable, scrollable help section.
     */
    private static JScrollPane section(String... lines) {

        JTextArea area = new JTextArea(
            String.join("\n", lines)
        );

        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);

        area.setFont(
            new Font(Font.SANS_SERIF, Font.PLAIN, 14)
        );

        area.setBorder(
            BorderFactory.createEmptyBorder(18, 22, 18, 22)
        );

        area.setCaretPosition(0);

        JScrollPane scroll = new JScrollPane(area);

        scroll.setBorder(
            BorderFactory.createEmptyBorder()
        );

        return scroll;
    }
}
