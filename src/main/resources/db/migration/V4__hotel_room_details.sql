-- Align existing hotel room capacities and amenity filters with the revised room categories.
UPDATE room SET capacity = CASE room_type WHEN 'STANDARD' THEN 1 WHEN 'FAMILY' THEN 2 WHEN 'DELUXE' THEN 4 END,
 facilities = CASE room_type
 WHEN 'STANDARD' THEN 'Wi-Fi, single bed and private bathroom'
 WHEN 'FAMILY' THEN 'Wi-Fi, two single beds and private bathroom'
 WHEN 'DELUXE' THEN 'Wi-Fi, two bedrooms, living room, dining room and kitchenette' END
 WHERE deleted=FALSE;
DELETE a FROM room_amenity a JOIN room r ON r.room_id=a.room_id WHERE r.deleted=FALSE
 AND a.amenity_code IN ('TOILETRY_KIT','BOTTLED_BODY_WASH','SIMPLE_MEALS','COOKING_ALLOWED','NO_COOKING','BREAKFAST');
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'TOILETRY_KIT' FROM room WHERE deleted=FALSE AND room_type='STANDARD';
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'BOTTLED_BODY_WASH' FROM room WHERE deleted=FALSE AND room_type IN ('FAMILY','DELUXE');
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'NO_COOKING' FROM room WHERE deleted=FALSE AND room_type IN ('STANDARD','FAMILY');
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'BREAKFAST' FROM room WHERE deleted=FALSE AND room_type IN ('FAMILY','DELUXE');
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'SIMPLE_MEALS' FROM room WHERE deleted=FALSE AND room_type='DELUXE';
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'COOKING_ALLOWED' FROM room WHERE deleted=FALSE AND room_type='DELUXE';
