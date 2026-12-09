package group8.resort.domain;

import java.util.List;

/** Hotel room presentation details, shared by rooms in each category. */
public record RoomProfile(List<Item> capacity, List<Item> meals, List<Item> equipment,
                          String layout, int area, List<String> beds, String description) {
    public record Item(String icon, String text) {}
    private static Item item(String icon, String text) { return new Item(icon, text); }
    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();
    public static RoomProfile forRoom(Room room) {
        if (room.type() == RoomType.THEMED && room.themeProfile() != null) {
            try {
                var stored = JSON.readValue(room.themeProfile(), RoomProfile.class);
                var capacityItems = stored.capacity().stream().map(item -> item.icon().equals("guests")
                    ? new Item("guests", "Up to " + room.capacity() + (room.capacity() == 1 ? " guest" : " guests")) : item).toList();
                return new RoomProfile(capacityItems, stored.meals(), stored.equipment(), stored.layout(), stored.area(), stored.beds(), stored.description());
            }
            catch (com.fasterxml.jackson.core.JsonProcessingException error) {
                throw new IllegalStateException("Invalid themed room profile for room " + room.number(), error);
            }
        }
        var capacity = new java.util.ArrayList<Item>();
        capacity.add(item("guests", "Up to " + room.capacity() + (room.capacity() == 1 ? " guest" : " guests")));
        capacity.add(item("room", room.type() == RoomType.DELUXE ? "2 bedrooms" : "1 bedroom"));
        capacity.add(item("bed", switch (room.type()) {
            case THEMED -> "1 king bed";
            case STANDARD -> "1 single bed";
            case FAMILY -> "2 single beds";
            case DELUXE -> "2 single beds + 1 king bed";
        }));
        capacity.add(item("bath", "1 bathroom"));
        if (room.type() == RoomType.DELUXE) {
            capacity.add(item("sofa", "1 living room"));
            capacity.add(item("meal", "1 dining room"));
        }
        var devices = new java.util.ArrayList<Item>(List.of(
            item("wifi", "Wi-Fi"), item("climate", "Air conditioning"), item("tv", "Television"),
            item("bath", "Private shower"), item("water", "24-hour hot water"),
            item("towel", "Bath towels"), item("dryer", "Hair dryer"), item("kettle", "Electric kettle"),
            item("slippers", "Slippers")));
        if (room.type() != RoomType.DELUXE) devices.add(item("bottle", "Disposable toiletry kit"));
        else {
            devices.add(item("bottle", "Shampoo & large-bottle body wash"));
        }
        if (room.type() != RoomType.STANDARD) devices.add(item("fridge", "Refrigerator"));
        return switch (room.type()) {
            case THEMED -> new RoomProfile(capacity, List.of(item("meal", "Breakfast")), devices,
                "1 bedroom · 1 bathroom", 38, List.of("Bedroom: 1 king bed · 1.8 × 2.0 m"),
                "A distinctive retreat with thoughtful details, a comfortable king bed and a private bathroom.");
            case STANDARD -> new RoomProfile(capacity, List.of(), devices, "1 bedroom · 1 bathroom", 22,
                List.of("Bedroom: 1 single bed · 1.0 × 2.0 m"),
                "A quiet, thoughtfully arranged room for one guest. A comfortable single bed, a private bathroom and everyday essentials make it an easy place to unwind after a day at the resort.");
            case FAMILY -> new RoomProfile(capacity, List.of(item("meal", "Breakfast")), devices,
                "1 bedroom · 1 bathroom", 30,
                List.of("Bedroom: 2 single beds · 1.0 × 2.0 m each"),
                "An airy room for two with separate single beds and a private bathroom. Enjoy a relaxed start with breakfast, then return to a comfortable space with a refrigerator and the essentials for a restful stay.");
            case DELUXE -> {
                devices.addAll(List.of(item("kitchen", "Kitchenette"), item("kitchen", "Induction hob"),
                    item("kitchen", "Microwave"), item("meal", "Cookware & tableware"),
                    item("meal", "Dining table"), item("kettle", "Coffee machine")));
                yield new RoomProfile(capacity, List.of(item("meal", "Breakfast"), item("meal", "Lunch"), item("meal", "Dinner")), devices,
                    "2 bedrooms · 1 living room · 1 dining room · 1 bathroom", 76,
                    List.of("Bedroom 1: 1 king bed · 1.8 × 2.0 m", "Bedroom 2: 2 single beds · 1.0 × 2.0 m each"),
                    "A spacious retreat for up to four guests, with two bedrooms and separate living and dining rooms. Share a meal, prepare something simple in the kitchenette, or settle into the living room after exploring the resort. Breakfast, lunch and dinner are provided.");
            }
        };
    }
}
