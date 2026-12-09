package group8.resort.domain;

public enum RoomType {
    STANDARD("Standard"), DELUXE("Deluxe"), FAMILY("Double"), THEMED("Themed");
    private final String displayName;
    RoomType(String displayName) { this.displayName = displayName; }
    public String displayName() { return displayName; }
}

