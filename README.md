
# CampusAtlas
### Smart Campus Facilities Management System

**Advanced Databases (PDBe) — 2026/2027**  
Faculty of Information Technology  
Brno University of Technology

## Running the project

**Prerequisites:** JDK 21 and access to an Oracle 18c database with
Spatial and Multimedia support — the campus server, or a local
Oracle 18c XE instance (see [docs/db_setup.md](docs/db_setup.md)).

From the project root:

### macOS / Linux

```bash
./run.sh          # or: bash ./gradlew run
```

### Windows

```bat
.\run.bat         REM or: .\gradlew.bat run
```

The application opens a **login dialog** on startup — enter your
Oracle host, port, service name, username and password. For the
university environment, use the Advanced Databases course connection
details. No password is stored in the source.

> **First run:** the Gradle wrapper downloads its dependencies
> automatically. If the database schema is not loaded yet, run
> `schema/schema.sql` and then `schema/sample_data.sql` in Oracle SQL
> Developer first — see [Database Setup](#8-database-setup).

---

## 1. Overview

CampusAtlas is a Java desktop application for managing and
analysing spatial and multimedia data on a fictional university
campus.

It combines relational data, Oracle Spatial, and Oracle
Multimedia through an interactive graphical interface.

Users can create and edit campus facilities, perform spatial
queries, manage facility photographs, and search for visually
similar images.

## 2. Technologies

- Java Swing and Java2D — desktop user interface
- Oracle Database 18c — relational database
- Oracle Spatial — SDO_GEOMETRY and spatial operations
- Oracle Multimedia — ORDImage and SI_StillImage
- Oracle JDBC — database connectivity
- Gradle — build automation
- Git and GitHub — version control

## 3. Database Design

The database contains six principal tables:

| Table | Description |
|---|---|
| BUILDING | Campus buildings |
| PARKING_AREA | Parking facilities |
| WALKWAY | Pedestrian pathways |
| GREEN_SPACE | Parks and landscaped areas |
| WATER_AREA | Ponds and water features |
| FACILITY_IMAGE | Photographs and multimedia features |

The five spatial tables use SDO_GEOMETRY and have spatial
indexes.

FACILITY_IMAGE stores photographs using ORDImage and includes
columns for extracted visual features.

Database triggers enforce valid facility-image associations
and remove associated images when facilities are deleted.

## 4. Application Features

### Interactive Campus Map

- Display five categories of campus facilities
- Create facilities by drawing on the map
- Select and rename facilities
- Move facilities using drag-and-drop
- Resize geometries using interactive handles
- Delete facilities
- Pan and zoom the map
- Reload updated geometry from Oracle

### Spatial Queries

The application supports:

- SDO_RELATE — spatial relationships
- SDO_WITHIN_DISTANCE — proximity searches
- SDO_NN — nearest-neighbour searches
- SDO_GEOM.SDO_AREA — polygon area
- SDO_GEOM.SDO_LENGTH — line length
- SDO_GEOM.SDO_DISTANCE — geometry distance

### Multimedia Operations

- Upload facility photographs
- View photographs stored in Oracle
- Replace existing photographs
- Rotate photographs
- Export photographs
- Delete photographs

### Content-Based Image Search

Images can be compared using four visual features:

- Average colour
- Colour histogram
- Positional colour
- Texture

Oracle's SI_ScoreByFtrList is used to calculate similarity
scores.

Users can adjust feature weights through the graphical
search interface.

SI_InitFeatures is used to retain extracted features and
improve similarity-search performance.

## 5. Requirements

Development and testing environment:

- JDK 21
- Oracle Database 18c with Spatial and Multimedia support
- Oracle database credentials
- Network access to the Oracle server
- Internet access for the initial Gradle dependency download

Development and functional testing have been performed
on macOS.

The application uses portable Java technologies, but
complete Windows and Linux execution testing has not yet
been confirmed.

## 6. Building the Application

Open a terminal in the project root.

### macOS / Linux

```bash
bash ./gradlew build
```

### Windows

```bat
.\gradlew.bat build
```

The Gradle wrapper downloads the necessary Gradle version
and dependencies if they are not already cached.

## 7. Running CampusAtlas

### macOS / Linux

```bash
bash ./gradlew run
```

### Windows

```bat
.\gradlew.bat run
```

The application opens the CampusAtlas desktop interface.

### Oracle Connection

Enter the following information in the connection dialog:

1. Database hostname
2. Port
3. Service name
4. Username
5. Password

For the university environment, use the Oracle connection
details provided for the Advanced Databases course.

No password is hardcoded in the application source.

## 8. Database Setup

The database creation script is:

`schema/schema.sql`

Execute this script in Oracle SQL Developer when setting
up a fresh project schema.

It creates the tables, spatial metadata, indexes, and
integrity triggers.

**WARNING:** The schema script drops existing project
tables. Do not execute it against an existing database
containing data you need to preserve.

The application includes a sample-data reinitialisation
option under the File menu.

**WARNING:** Reinitialisation removes existing facilities
and associated photographs before loading demonstration
spatial data.

For this reason, avoid reinitialising an existing populated
demonstration database.

### Fresh database setup with demonstration images

For a **fresh/disposable Oracle 18c schema only**, follow this order:

1. Run `schema/schema.sql` in Oracle SQL Developer to create the tables, spatial metadata, indexes, and triggers.
2. Run `schema/sample_data.sql` to load the 29 example spatial facilities. **This script deletes existing CampusAtlas facilities and images.**
3. Launch with `bash ./gradlew run`, connect to Oracle, and choose **File > Import demo photos...**.
4. Select the repository's `demo_images` folder if not already selected, then confirm. The importer targets eight included example photographs; it skips facilities already holding images, and does not delete or replace any.
5. Open a sample facility, click **Manage images...**, and use **Find similar...** to demonstrate Oracle content-based image retrieval.

The `demo_images/IMAGE_MAPPING.txt` file maps photo filenames to the example facility names. The team's existing Oracle demo database may contain a ninth independently uploaded Science Hall image. The importer restores the **eight bundled photographs** for a fresh database; the ninth is not needed to demonstrate this feature.

**Do not run `schema/schema.sql`, `schema/sample_data.sql`, or File > Reinitialise sample data against the existing populated university demo database.** They can delete your facilities and images. Use the photo importer alone if you want to add photos to existing facilities without images.

## 9. User Guide

### Creating a Facility

1. Choose a facility category from the toolbar.
2. Left-click on the map to add geometry points.
3. Right-click or double-click to finish.
4. Enter a facility name.

### Moving or Resizing a Facility

1. Click Select.
2. Click the facility.
3. Drag the selected facility to move it.
4. Drag a blue resize handle to change its dimensions.
5. Release the mouse to save the geometry to Oracle.

### Managing Photographs

1. Select a facility.
2. Click Manage images.
3. Upload, replace, rotate, export, or delete an image.
4. Use Find similar for content-based image searches.

### Running Spatial Queries

1. Open View > Spatial queries.
2. Select the required operation.
3. Supply the relevant query parameters.
4. View the results.

## 10. Repository Structure

```text
advanced-db-project/
├── demo_images/                 # 8 example photo files and IMAGE_MAPPING.txt
├── docs/
│   ├── README.md
│   ├── db_setup.md
│   └── reviews/
├── schema/
│   ├── schema.sql
│   ├── sample_data.sql
│   ├── validate_geometry.sql
│   ├── test_spatial_operators.sql
│   └── test_spatial_analysis.sql
├── src/
│   └── main/
│       ├── java/dbs/oracle_project/
│       │   ├── App.java
│       │   ├── dao/
│       │   ├── db/
│       │   ├── model/
│       │   ├── ui/
│       │   └── util/
│       └── resources/
├── build.gradle.kts
├── settings.gradle.kts
├── gradlew
├── gradlew.bat
└── README.md
```

## 11. Testing

The following functionality has been demonstrated using
the university Oracle database:

- Database connectivity
- Loading demonstration spatial objects
- SQL spatial operations and geometric calculations
- Creating and moving facilities
- Interactive resizing of a building
- Persistence of resized geometry after database reload
- Image uploading and replacement
- Image rotation
- Content-based image similarity search
- Image-feature caching after image replacement

In a small test dataset, enabling Oracle image-feature
caching reduced a similarity-search operation from
approximately 20 seconds to 39 milliseconds.

These timings represent specific experimental results,
not guaranteed performance for other datasets.

## 12. Known Limitations

- The campus uses a fictional Cartesian coordinate system.
- The application is an academic prototype.
- Oracle Multimedia requires compatible Oracle components.
- Image matching performance depends on feature caching.
- Images must be imported separately after loading the sample spatial facilities.
- Complete Windows and Linux testing remains outstanding.
- Final end-to-end testing and packaging are still in progress.

## 13. Further Documentation

Technical planning, database setup instructions, and
collaboration records are available in `docs/`.

The original implementation plan is retained as a historical
planning document. Some planned implementation details have
been updated during development.

## 14. Repository

https://github.com/xsinkoi00/advanced-db-project

CampusAtlas demonstrates the integration of relational,
spatial, and multimedia database technologies through a
Java desktop application.
