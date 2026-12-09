package group8.resort.domain;

import java.math.BigDecimal;

public record Room(long id, String number, RoomType type, BigDecimal nightlyRate, int capacity,
                   String facilities, RoomStatus status, boolean deleted,
                   String themeName, String themeImage, String themeProfile, int inventoryTotal) {
    public Room(long id, String number, RoomType type, BigDecimal nightlyRate, int capacity, String facilities,
                RoomStatus status, boolean deleted, String themeName, String themeImage, String themeProfile) {
        this(id, number, type, nightlyRate, capacity, facilities, status, deleted, themeName, themeImage, themeProfile, 1);
    }
    public Room(long id, String number, RoomType type, BigDecimal nightlyRate, int capacity,
                String facilities, RoomStatus status, boolean deleted) {
        this(id, number, type, nightlyRate, capacity, facilities, status, deleted, null, null, null);
    }
    public String displayName() {
        return switch (type) {
            case STANDARD -> "Standard Room";
            case FAMILY -> "Double Room";
            case DELUXE -> "Suite";
            case THEMED -> themeName != null && !themeName.isBlank() ? themeName : "Themed room";
        };
    }
    public String imageFile() {
        return type == RoomType.THEMED && themeImage != null && !themeImage.isBlank() ? themeImage : type.name().toLowerCase(java.util.Locale.ROOT) + ".webp";
    }
    public java.util.List<String> listingTags() {
        if (type == RoomType.THEMED) return RoomProfile.forRoom(this).capacity().stream().map(RoomProfile.Item::text).toList();
        var tags = new java.util.ArrayList<String>();
        tags.add(type == RoomType.DELUXE ? "2 bedrooms" : "1 bedroom");
        if (type == RoomType.DELUXE) {
            tags.add("1 living room");
            tags.add("1 dining room");
        }
        tags.add("1 bathroom");
        tags.add(switch (type) {
            case THEMED -> "1 king bed";
            case STANDARD -> "1 single bed";
            case FAMILY -> "2 single beds";
            case DELUXE -> "2 single beds + 1 king bed";
        });
        tags.add("Up to " + capacity + (capacity == 1 ? " guest" : " guests"));
        return java.util.List.copyOf(tags);
    }

    public boolean isBookable(int guests) {
        return !deleted && status == RoomStatus.AVAILABLE && guests > 0 && guests <= capacity;
    }
    public Room softDelete() {
        return new Room(id, number, type, nightlyRate, capacity, facilities, status, true, themeName, themeImage, themeProfile, inventoryTotal);
    }
    public Room setStatus(RoomStatus newStatus) {
        return new Room(id, number, type, nightlyRate, capacity, facilities, newStatus, deleted, themeName, themeImage, themeProfile, inventoryTotal);
    }
}
