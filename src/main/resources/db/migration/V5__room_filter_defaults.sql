-- Keep the three hotel categories aligned with the requested filter defaults.
DELETE a FROM room_amenity a JOIN room r ON r.room_id=a.room_id WHERE r.deleted=FALSE
 AND a.amenity_code IN ('PETS_ALLOWED','NO_PETS','SMOKING_ALLOWED','NO_SMOKING','TOILETRY_KIT','BOTTLED_BODY_WASH','SIMPLE_MEALS','COOKING_ALLOWED','NO_COOKING');
INSERT INTO room_amenity(room_id,amenity_code) SELECT room_id,'NO_PETS' FROM room WHERE deleted=FALSE;
INSERT INTO room_amenity(room_id,amenity_code) SELECT room_id,'SMOKING_ALLOWED' FROM room WHERE deleted=FALSE;
INSERT INTO room_amenity(room_id,amenity_code) SELECT room_id,'TOILETRY_KIT' FROM room WHERE deleted=FALSE AND room_type IN ('STANDARD','FAMILY');
INSERT INTO room_amenity(room_id,amenity_code) SELECT room_id,'BOTTLED_BODY_WASH' FROM room WHERE deleted=FALSE AND room_type='DELUXE';
INSERT INTO room_amenity(room_id,amenity_code) SELECT room_id,'COOKING_ALLOWED' FROM room WHERE deleted=FALSE AND room_type='DELUXE';
INSERT INTO room_amenity(room_id,amenity_code) SELECT room_id,'SIMPLE_MEALS' FROM room WHERE deleted=FALSE AND room_type='DELUXE';
INSERT INTO room_amenity(room_id,amenity_code) SELECT room_id,'NO_COOKING' FROM room WHERE deleted=FALSE AND room_type IN ('STANDARD','FAMILY');
