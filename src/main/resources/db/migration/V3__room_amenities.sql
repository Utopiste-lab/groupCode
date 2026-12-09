CREATE TABLE room_amenity (
 room_id BIGINT NOT NULL,
 amenity_code VARCHAR(32) NOT NULL,
 PRIMARY KEY(room_id, amenity_code),
 CONSTRAINT fk_room_amenity_room FOREIGN KEY(room_id) REFERENCES room(room_id),
 CONSTRAINT ck_room_amenity_code CHECK(amenity_code IN ('TOILETRY_KIT','BOTTLED_BODY_WASH','SIMPLE_MEALS','COOKING_ALLOWED','NO_COOKING','PETS_ALLOWED','NO_PETS','SMOKING_ALLOWED','NO_SMOKING','BREAKFAST'))
);
-- Existing descriptions only establish light meal preparation for kitchenette rooms.
INSERT INTO room_amenity(room_id, amenity_code)
SELECT room_id, 'SIMPLE_MEALS' FROM room WHERE LOWER(facilities) LIKE '%kitchenette%';
