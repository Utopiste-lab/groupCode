package group8.resort.domain;

import java.util.Set;
import group8.resort.service.RuleViolation;

public enum Amenity {
    TOILETRY_KIT("Disposable toiletries", ""),
    BOTTLED_BODY_WASH("Large-bottle body wash", ""),
    SIMPLE_MEALS("Light meal preparation", "NO_COOKING"),
    COOKING_ALLOWED("Cooking allowed", "NO_COOKING"),
    NO_COOKING("No cooking", "SIMPLE_MEALS COOKING_ALLOWED"),
    PETS_ALLOWED("Pets allowed", "NO_PETS"),
    NO_PETS("No pets", "PETS_ALLOWED"),
    SMOKING_ALLOWED("Smoking allowed", "NO_SMOKING"),
    NO_SMOKING("No smoking", "SMOKING_ALLOWED"),
    BREAKFAST("Breakfast included", "");
    private final String label;
    private final String conflicts;
    Amenity(String label, String conflicts) { this.label = label; this.conflicts = conflicts; }
    public String displayName() { return label; }
    public String conflicts() { return conflicts; }
    public static void validate(Set<Amenity> selected) {
        for (Amenity item : selected) {
            for (String conflict : item.conflicts.split(" ")) {
                if (!conflict.isEmpty() && selected.contains(Amenity.valueOf(conflict))) {
                    throw new RuleViolation("Choose only one of the conflicting room features.");
                }
            }
        }
    }
}
