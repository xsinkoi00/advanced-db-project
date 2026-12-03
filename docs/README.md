
# CampusAtlas — Project Documentation

**Smart Campus Facilities Management System**

Advanced Databases (PDBe)  
Faculty of Information Technology  
Brno University of Technology  
Academic Year 2026/2027

## 1. About This Directory

This directory contains supporting technical documentation,
development plans, database setup instructions, and team
collaboration records for CampusAtlas.

CampusAtlas is a Java Swing application integrating Oracle
relational, spatial, and multimedia database technologies.

Application source code is located in `../src/`.
Database scripts are located in `../schema/`.

## 2. Documentation Files

| File | Description |
|------|-------------|
| [IMPLEMENTATION_PLAN.md](./IMPLEMENTATION_PLAN.md) | Original development plan, architecture, requirements, and implementation phases |
| [db_setup.md](./db_setup.md) | Instructions for configuring a local Oracle development environment |
| [supervisor_email.md](./supervisor_email.md) | Draft correspondence concerning technical implementation decisions |
| [reviews/](./reviews/) | Team collaboration and review records |

Note: The implementation plan documents the original development
strategy. Some planned phases and technical details have since
been completed or superseded by the working application.

The project plan was submitted separately and is not currently
included in this repository directory.

## 3. Implemented Database Components

The database contains six principal tables:

- BUILDING
- PARKING_AREA
- WALKWAY
- GREEN_SPACE
- WATER_AREA
- FACILITY_IMAGE

Spatial geometries are stored using Oracle SDO_GEOMETRY.

The schema includes spatial indexes, relational constraints,
multimedia feature columns, and integrity triggers for
associating photographs with facilities.

## 4. Implemented Application Features

### Spatial Data Management

- Interactive 2D campus map
- Five facility categories
- Creation and deletion of facilities
- Facility selection and renaming
- Drag-and-drop movement
- Interactive geometry resizing
- Persistent geometry updates in Oracle
- Zooming and panning

### Spatial Analysis

Implemented spatial operations include:

- SDO_RELATE
- SDO_WITHIN_DISTANCE
- SDO_NN
- SDO_GEOM.SDO_AREA
- SDO_GEOM.SDO_LENGTH
- SDO_GEOM.SDO_DISTANCE

The corresponding SQL test scripts are located in
the `../schema/` directory.

### Multimedia Management

- Uploading photographs
- Viewing stored photographs
- Replacing photographs
- Rotating photographs
- Deleting and exporting photographs
- Content-based image similarity search

Multimedia processing uses Oracle ORDImage,
SI_StillImage, and SI_ScoreByFtrList.

Oracle feature caching is implemented using
SI_InitFeatures to accelerate similarity searches.

## 5. Testing Progress

The application has been tested against the university
Oracle database.

Confirmed tests include:

- Successful database connection
- Loading demonstration spatial objects
- Execution of spatial operators and functions
- Building creation
- Facility movement and resizing
- Persistence of resized geometry after database reload
- Image uploads and replacements
- Image rotation
- Image similarity search
- Image-feature caching after replacement

In a small test dataset, image similarity search improved
from approximately 20 seconds to 39 milliseconds after
enabling cached image features.

These measurements are demonstration results, not
guaranteed performance for larger datasets.

## 6. Remaining Finalisation Tasks

The following activities require completion or verification
before final submission:

- Complete the main project README
- Update in-application Help documentation
- Perform final end-to-end application testing
- Verify feature caching on fresh image uploads
- Prepare the final multimedia demonstration dataset
- Verify compatibility with additional operating systems
  where practical
- Prepare and inspect the submission ZIP
- Rehearse the project defence demonstration

## 7. Database Safety

The schema creation script can drop existing project tables.

The application's sample-data reinitialisation operation
deletes existing demonstration facilities and images before
loading the sample dataset.

These operations must not be executed against a database
containing information that needs to be preserved.

## 8. Collaboration

CampusAtlas is developed collaboratively using GitHub.

Contributions are organised through branches, commits,
pull requests, and documented reviews.

The `feature/final-integration` branch contains ongoing
final integration improvements.

## 9. Documentation Conventions

- Use Markdown for project documentation.
- Use ISO-formatted dates (YYYY-MM-DD).
- Do not commit passwords or other sensitive credentials.
- Keep documentation consistent with tested functionality.
- Record known limitations rather than claiming
  unverified features are complete.
