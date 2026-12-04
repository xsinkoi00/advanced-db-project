-- CampusAtlas: NON-DESTRUCTIVE MAP MERGE for Izu's expanded sample data
-- Generated from src/main/resources/data/sample_facilities.sql
-- DO NOT RUN schema/sample_data.sql or click Reinitialise sample data.
-- Keeps original row IDs and associated FACILITY_IMAGE records.
-- No DELETE, DROP, TRUNCATE, or COMMIT in this file.
-- Run with SQL Developer F5 after reviewing geometry preflight.
-- If anything fails, use ROLLBACK in the same SQL Developer session.
-- If all checks pass, COMMIT manually after review.
-- Leave CampusAtlas closed while executing.

SAVEPOINT CA_MAP_MERGE_START;

PROMPT Image records before map merge:
SELECT id, category, facility_id FROM facility_image ORDER BY id;

-- building: Main Library
MERGE INTO building d
USING (SELECT
    'Main Library' AS name,
    'ACADEMIC' AS use_type,
    'Three-floor reading and reference library' AS description,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(-1021.33550465841, 179.240913282511, -851.335504658414, 179.240913282511, -851.335504658414, 359.240913282511, -1021.33550465841, 359.240913282511, -1021.33550465841, 179.240913282511)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.use_type = src.use_type,
    d.description = src.description,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, use_type, description, geom)
  VALUES (src.name, src.use_type, src.description, src.geom);

-- building: Science Hall
MERGE INTO building d
USING (SELECT
    'Science Hall' AS name,
    'ACADEMIC' AS use_type,
    'Physics and chemistry labs' AS description,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(410, 730, 610, 730, 610, 910, 410, 910, 410, 730)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.use_type = src.use_type,
    d.description = src.description,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, use_type, description, geom)
  VALUES (src.name, src.use_type, src.description, src.geom);

-- building: Administration
MERGE INTO building d
USING (SELECT
    'Administration' AS name,
    'ADMIN' AS use_type,
    'Registrar and finance offices' AS description,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(824.240145024871, 781.336409154926, 994.240145024871, 781.336409154926, 994.240145024871, 961.336409154926, 824.240145024871, 961.336409154926, 824.240145024871, 781.336409154926)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.use_type = src.use_type,
    d.description = src.description,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, use_type, description, geom)
  VALUES (src.name, src.use_type, src.description, src.geom);

-- building: Cafeteria
MERGE INTO building d
USING (SELECT
    'Cafeteria' AS name,
    'SERVICE' AS use_type,
    'Main dining hall' AS description,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(90, 430, 260, 430, 260, 600, 90, 600, 90, 430)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.use_type = src.use_type,
    d.description = src.description,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, use_type, description, geom)
  VALUES (src.name, src.use_type, src.description, src.geom);

-- building: East Dormitory
MERGE INTO building d
USING (SELECT
    'East Dormitory' AS name,
    'RESIDENTIAL' AS use_type,
    'Student housing, 180 rooms' AS description,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(720, 120, 930, 120, 930, 320, 720, 320, 720, 120)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.use_type = src.use_type,
    d.description = src.description,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, use_type, description, geom)
  VALUES (src.name, src.use_type, src.description, src.geom);

-- building: warehouse
MERGE INTO building d
USING (SELECT
    'warehouse' AS name,
    NULL AS use_type,
    NULL AS description,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(1521.05957537434, 173.464906751468, 1517.62092010598, 161.429613312195, 1522.77890300852, 159.710285678013, 1624.21923342525, 156.271630409649, 1761.76544415981, 154.552302775467, 1784.11670340417, 164.868268580559, 1789.27468630672, 195.816165995833, 1794.43266920926, 254.273305558017, 1794.43266920926, 374.626239950749, 1809.9066179169, 531.0850546613, 1770.36208233072, 608.454798199485, 1619.06125052271, 613.612781102031, 1507.30495430089, 617.051436370394, 1467.7604187147, 603.296815296939, 1466.04109108052, 498.417829611845, 1464.32176344634, 421.04808607366, 1411.0226067867, 329.923721462021, 1429.9352107627, 261.150616094744, 1521.05957537434, 173.464906751468)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.use_type = src.use_type,
    d.description = src.description,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, use_type, description, geom)
  VALUES (src.name, src.use_type, src.description, src.geom);

-- parking_area: North Parking Lot
MERGE INTO parking_area d
USING (SELECT
    'North Parking Lot' AS name,
    120 AS capacity,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(410, 940, 700, 940, 700, 995, 410, 995, 410, 940)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.capacity = src.capacity,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, capacity, geom)
  VALUES (src.name, src.capacity, src.geom);

-- parking_area: East Parking Lot
MERGE INTO parking_area d
USING (SELECT
    'East Parking Lot' AS name,
    80 AS capacity,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(1438.32419475187, 733.109680342298, 1493.32419475187, 733.109680342298, 1493.32419475187, 1213.1096803423, 1438.32419475187, 1213.1096803423, 1438.32419475187, 733.109680342298)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.capacity = src.capacity,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, capacity, geom)
  VALUES (src.name, src.capacity, src.geom);

-- parking_area: South Parking Lot
MERGE INTO parking_area d
USING (SELECT
    'South Parking Lot' AS name,
    60 AS capacity,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(1295.10986607684, -59.7489025042944, 1625.10986607684, -59.7489025042944, 1625.10986607684, .251097495705599, 1295.10986607684, .251097495705599, 1295.10986607684, -59.7489025042944)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.capacity = src.capacity,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, capacity, geom)
  VALUES (src.name, src.capacity, src.geom);

-- parking_area: West Staff Parking
MERGE INTO parking_area d
USING (SELECT
    'West Staff Parking' AS name,
    20 AS capacity,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(-294.12115876503, 126.710605330316, -239.12115876503, 126.710605330316, -239.12115876503, 426.710605330315, -294.12115876503, 426.710605330315, -294.12115876503, 126.710605330316)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.capacity = src.capacity,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, capacity, geom)
  VALUES (src.name, src.capacity, src.geom);

-- walkway: Main Pedestrian Path
MERGE INTO walkway d
USING (SELECT
    'Main Pedestrian Path' AS name,
    'PAVED' AS path_type,
    SDO_GEOMETRY(2002, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,2,1),
    SDO_ORDINATE_ARRAY(82.4024945627934, 924.700199338108, 462.402494562793, 924.700199338108, 812.402494562794, 924.700199338108)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.path_type = src.path_type,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, path_type, geom)
  VALUES (src.name, src.path_type, src.geom);

-- walkway: Library Connector
MERGE INTO walkway d
USING (SELECT
    'Library Connector' AS name,
    'PAVED' AS path_type,
    SDO_GEOMETRY(2002, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,2,1),
    SDO_ORDINATE_ARRAY(310, 820, 310, 640)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.path_type = src.path_type,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, path_type, geom)
  VALUES (src.name, src.path_type, src.geom);

-- walkway: North-South Spine
MERGE INTO walkway d
USING (SELECT
    'North-South Spine' AS name,
    'PAVED' AS path_type,
    SDO_GEOMETRY(2002, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,2,1),
    SDO_ORDINATE_ARRAY(340, 100, 340, 920)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.path_type = src.path_type,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, path_type, geom)
  VALUES (src.name, src.path_type, src.geom);

-- walkway: East-West Cross
MERGE INTO walkway d
USING (SELECT
    'East-West Cross' AS name,
    'GRAVEL' AS path_type,
    SDO_GEOMETRY(2002, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,2,1),
    SDO_ORDINATE_ARRAY(68.5966381709094, 372.035293439273, 948.59663817091, 372.035293439273)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.path_type = src.path_type,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, path_type, geom)
  VALUES (src.name, src.path_type, src.geom);

-- walkway: east walk way
MERGE INTO walkway d
USING (SELECT
    'east walk way' AS name,
    NULL AS path_type,
    SDO_GEOMETRY(2002, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,2,1),
    SDO_ORDINATE_ARRAY(951.380763364548, 372.46866435295, 1436.9443051392, 732.817985709332)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.path_type = src.path_type,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, path_type, geom)
  VALUES (src.name, src.path_type, src.geom);

-- walkway: the isolated library
MERGE INTO walkway d
USING (SELECT
    'the isolated library' AS name,
    NULL AS path_type,
    SDO_GEOMETRY(2002, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,2,1),
    SDO_ORDINATE_ARRAY(-850.131981012325, 350.451549905388, -561.706784441261, 418.143177672067, -461.640899916606, 559.412661706875, -463.112457041968, 761.015987881547, -577.893912820249, 866.968100907652, -413.079514779641, 940.545957175781, -268.866916494109, 846.366301152576, -161.443246342641, 650.649203479354, -111.410304080314, 813.9920443946, .428037447241951, 891.984572038816, 94.6076934704469, 924.358828796793)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.path_type = src.path_type,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, path_type, geom)
  VALUES (src.name, src.path_type, src.geom);

-- walkway: southern car park
MERGE INTO walkway d
USING (SELECT
    'southern car park' AS name,
    NULL AS path_type,
    SDO_GEOMETRY(2002, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,2,1),
    SDO_ORDINATE_ARRAY(339.881490691392, 101.253146115829, 389.741992082667, 13.5674367725531, 415.531906595395, -25.9770988136303, 461.953752718306, -36.2930646187216, 499.778960670308, -39.7317198870854, 523.849547548854, -15.661133008539, 563.394083135038, 13.5674367725531, 594.341980550311, 15.2867644067349, 654.518447746677, -.187184300902027, 668.273068820132, -29.4157540819941, 743.923484724135, -68.9602896681774, 853.960453311776, -89.5922212783601, 929.610869215779, -82.7149107416325, 1034.48985490087, -63.8023067656318, 1099.82430499979, -38.0123922529035, 1182.35203144052, -34.5737369845397, 1233.93186046597, -34.5737369845397, 1294.10832766234, -29.4157540819941)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.path_type = src.path_type,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, path_type, geom)
  VALUES (src.name, src.path_type, src.geom);

-- walkway: all roads lead to the warehouse
MERGE INTO walkway d
USING (SELECT
    'all roads lead to the warehouse' AS name,
    NULL AS path_type,
    SDO_GEOMETRY(2002, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,2,1),
    SDO_ORDINATE_ARRAY(951.962128460144, 371.187584682385, 977.752042972872, 367.748929414021, 1080.91170102378, 333.362376730384, 1206.42261831906, 243.957339752926, 1335.3721908827, 197.535493630015, 1395.54865807907, 238.79935685038, 1414.46126205507, 262.869943728926, 1426.49655549434, 273.185909534018)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.path_type = src.path_type,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, path_type, geom)
  VALUES (src.name, src.path_type, src.geom);

-- walkway: to west car park
MERGE INTO walkway d
USING (SELECT
    'to west car park' AS name,
    NULL AS path_type,
    SDO_GEOMETRY(2002, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,2,1),
    SDO_ORDINATE_ARRAY(68.6137907752268, 371.786110751601, -108.687828988874, 337.846204713262, -239.558349102249, 289.678582727089)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.path_type = src.path_type,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, path_type, geom)
  VALUES (src.name, src.path_type, src.geom);

-- walkway: to main pond
MERGE INTO walkway d
USING (SELECT
    'to main pond' AS name,
    NULL AS path_type,
    SDO_GEOMETRY(2002, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,2,1),
    SDO_ORDINATE_ARRAY(338.346106088162, 102.503420405382, 313.29995750526, 68.3495814286969, 260.930737741009, 45.5803554442402, 176.68460159852, 6.87267127066387, 126.592304432715, -4.51194172156446, 106.100001046704, -50.0503936904778, 87.8846202591386, -77.3734648718258, 40.0692456917796, -81.9273100687171, -25.9615096631448, -81.9273100687171, -48.7307356476014, -79.6503874702715, -71.4999616320581, -79.6503874702715)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.path_type = src.path_type,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, path_type, geom)
  VALUES (src.name, src.path_type, src.geom);

-- green_space: Central Lawn
MERGE INTO green_space d
USING (SELECT
    'Central Lawn' AS name,
    'Y' AS managed,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(400, 430, 620, 430, 620, 650, 400, 650, 400, 430)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.managed = src.managed,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, managed, geom)
  VALUES (src.name, src.managed, src.geom);

-- green_space: North Garden
MERGE INTO green_space d
USING (SELECT
    'North Garden' AS name,
    'Y' AS managed,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(90, 940, 260, 940, 260, 995, 90, 995, 90, 940)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.managed = src.managed,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, managed, geom)
  VALUES (src.name, src.managed, src.geom);

-- green_space: Memorial Park
MERGE INTO green_space d
USING (SELECT
    'Memorial Park' AS name,
    'N' AS managed,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(400, 120, 620, 120, 620, 320, 400, 320, 400, 120)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.managed = src.managed,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, managed, geom)
  VALUES (src.name, src.managed, src.geom);

-- green_space: south park
MERGE INTO green_space d
USING (SELECT
    'south park' AS name,
    'Y' AS managed,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(580.682877678756, -175.605071301892, 591.571952695241, -171.980542775778, 611.535256892131, -177.417335564948, 640.572790269424, -195.539978195514, 722.240852893064, -208.22582803691, 758.537769614681, -199.164506721627, 774.871382139409, -170.168278512722, 773.056536303328, -137.547521777703, 745.833848762115, -108.551293568798, 691.388473679689, -108.551293568798, 660.536094466314, -90.4286509382323, 646.017327777667, -50.5588371509875, 624.239177744697, -7.06449483762958, 577.053186006594, -8.87675910068614, 549.830498465381, -8.87675910068614, 540.756269284976, -37.8729873095914, 508.08904423552, -63.2446869923835, 480.866356694307, -97.6777079904585, 486.31089420255, -130.298464725477, 542.571115121057, -168.356014249665, 580.682877678756, -175.605071301892)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.managed = src.managed,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, managed, geom)
  VALUES (src.name, src.managed, src.geom);

-- green_space: campus forest
MERGE INTO green_space d
USING (SELECT
    'campus forest' AS name,
    'Y' AS managed,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(-1285.62166925659, 957.772837915403, -1287.46548832416, 957.772837915403, -1340.93624128388, 918.343435876152, -1425.75191839241, 889.667507120333, -1453.40920440606, 817.977685230784, -1431.28337559514, 751.664599982953, -1418.3766421221, 536.595134314308, -1411.0013658518, 373.500789515586, -1372.28116543269, 265.966056681264, -1274.55875485113, 244.459110114399, -1160.24197266137, 258.797074492309, -1062.51956207981, 362.747316232153, -968.484789633398, 461.320821330282, -758.289415929659, 445.190611405134, -592.345699847759, 473.866540160953, -524.124394347423, 534.802888767069, -511.217660874386, 644.12986714863, -583.126604509876, 672.80579590445, -656.879367212943, 810.80870304183, -695.599567632052, 920.135681423391, -741.695044321469, 1006.16346769085, -861.543283713951, 1047.38511527734, -1007.2049900525, 1022.293677616, -1174.99252520198, 977.487538935029, -1285.62166925659, 957.772837915403)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.managed = src.managed,
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, managed, geom)
  VALUES (src.name, src.managed, src.geom);

-- water_area: Central Fountain
MERGE INTO water_area d
USING (SELECT
    'Central Fountain' AS name,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(480.989888345352, 500, 540.989888345352, 500, 540.989888345352, 560, 480.989888345352, 560, 480.989888345352, 500)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, geom)
  VALUES (src.name, src.geom);

-- water_area: southern pond
MERGE INTO water_area d
USING (SELECT
    'southern pond' AS name,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(614.973912160494, -134.294739767089, 625.289877965585, -137.733395035453, 637.325171404859, -137.733395035453, 649.360464844132, -134.294739767089, 637.325171404859, -111.943480522725, 609.815929257948, -89.5922212783601, 571.990721305947, -89.5922212783601, 547.920134427401, -99.9081870834514, 544.481479159037, -111.943480522725, 565.113410769219, -127.417429230362, 590.903325281948, -132.575412132907, 614.973912160494, -134.294739767089)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, geom)
  VALUES (src.name, src.geom);

-- water_area: forest pond
MERGE INTO water_area d
USING (SELECT
    'forest pond' AS name,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(-1078.56380750866, 366.02960177984, -1071.68649697194, 367.748929414021, -1066.52851406939, 396.977499195114, -1097.47641148466, 407.293465000205, -1145.61758524176, 383.222878121658, -1198.9167419014, 369.468257048203, -1305.51505522067, 410.732120268568, -1357.09488424613, 388.380861024204, -1353.65622897776, 364.310274145658, -1331.3049697334, 321.327083291111, -1283.16379597631, 317.888428022747, -1228.14531168249, 285.221202973291, -1207.5133800723, 283.501875339109, -1147.33691287594, 302.41447931511, -1092.31842858212, 345.397670169657, -1078.56380750866, 366.02960177984)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, geom)
  VALUES (src.name, src.geom);

-- water_area: Main Pond
MERGE INTO water_area d
USING (SELECT
    'Main Pond' AS name,
    SDO_GEOMETRY(2003, NULL, NULL,
    SDO_ELEM_INFO_ARRAY(1,1003,1),
    SDO_ORDINATE_ARRAY(-120.395302511169, -195.126961268666, -116.840048242243, -196.179653824461, -68.2515732335768, -181.441958043332, -39.8095390821628, -153.019259036868, -35.0692000569274, -117.227712139839, -70.6217427461949, -75.1200099080407, -129.875980561641, -61.4350066827062, -193.870557402323, -66.6984694616809, -216.387167772192, -89.8577056891701, -246.014286679915, -114.069634472454, -281.566829369183, -146.703103702098, -312.379033033215, -137.228870699943, -368.078016579734, -89.8577056891701, -422.591915369945, -93.0157833565549, -474.735644647537, -124.596560030404, -487.771576966935, -165.651569706407, -461.699712328139, -199.337731491846, -389.409542193295, -223.54966027513, -278.011575100256, -225.65504538672, -208.09157447803, -210.917349605591, -120.395302511169, -195.126961268666)) AS geom
  FROM dual) src
ON (d.name = src.name)
WHEN MATCHED THEN UPDATE SET
    d.geom = src.geom
WHEN NOT MATCHED THEN INSERT (name, geom)
  VALUES (src.name, src.geom);

PROMPT Map counts after merge (before commit):
SELECT 'BUILDING' category, COUNT(*) n FROM building
UNION ALL SELECT 'PARKING_AREA', COUNT(*) FROM parking_area
UNION ALL SELECT 'WALKWAY', COUNT(*) FROM walkway
UNION ALL SELECT 'GREEN_SPACE', COUNT(*) FROM green_space
UNION ALL SELECT 'WATER_AREA', COUNT(*) FROM water_area;

PROMPT Image records after map merge (must be same 4 IDs):
SELECT id, category, facility_id FROM facility_image ORDER BY id;

-- STOP HERE. Review before running COMMIT manually.
-- If incorrect: ROLLBACK TO CA_MAP_MERGE_START;
