ALTER TABLE room ADD COLUMN inventory_total INT NOT NULL DEFAULT 1 CHECK(inventory_total BETWEEN 1 AND 50);
UPDATE room SET inventory_total=3 WHERE deleted=FALSE;
ALTER TABLE booking ADD COLUMN room_quantity INT NOT NULL DEFAULT 1 CHECK(room_quantity BETWEEN 1 AND 50),
 ADD COLUMN contact_phone VARCHAR(32) NULL,
 ADD COLUMN guest_names JSON NULL;
