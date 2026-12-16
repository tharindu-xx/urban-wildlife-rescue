import java.util.Locale;
import java.util.Set;

final class RescueTeam {
    private final String id;
    private final Set<String> members;
    private final Set<Incident.AnimalType> animals;
    private final Set<String> skills;
    private final Set<String> equipment;
    private final String area;
    private final int capacity;
    private final boolean onDuty;

    RescueTeam(String id, Set<String> members, Set<Incident.AnimalType> animals,
               Set<String> skills, Set<String> equipment, String area, int capacity, boolean onDuty) {
        this.id = validateId(id);
        if (members.isEmpty() || animals.isEmpty()) {
            throw new IllegalArgumentException("A team needs at least one member and one animal category.");
        }
        this.members = Set.copyOf(members);
        this.animals = Set.copyOf(animals);
        this.skills = Set.copyOf(skills);
        this.equipment = Set.copyOf(equipment);
        this.area = Inputs.required(area, "Team service area");
        this.capacity = Inputs.positiveInt(Integer.toString(capacity), "Team capacity");
        this.onDuty = onDuty;
    }

    static String validateId(String value) {
        String id = Inputs.required(value, "Team ID").toUpperCase(Locale.ROOT);
        if (!id.matches("[A-Z0-9][A-Z0-9_-]*")) {
            throw new IllegalArgumentException("Team ID can use letters, digits, hyphens and underscores.");
        }
        return id;
    }

    static Set<Incident.AnimalType> parseAnimals(String value) {
        Set<Incident.AnimalType> types = new java.util.LinkedHashSet<>();
        for (String item : Inputs.list(value, "Animal category", false)) {
            types.add(Inputs.option(item, Incident.AnimalType.class, "animal category"));
        }
        return types;
    }

    RescueTeam withDuty(boolean working) {
        return new RescueTeam(id, members, animals, skills, equipment, area, capacity, working);
    }

    String status(int workload) {
        if (!onDuty) {
            return "Unavailable";
        }
        return workload == 0 ? "Available" : "Assigned";
    }

    String id() { return id; }
    Set<String> members() { return members; }
    Set<Incident.AnimalType> animals() { return animals; }
    Set<String> skills() { return skills; }
    Set<String> equipment() { return equipment; }
    String area() { return area; }
    int capacity() { return capacity; }
    boolean onDuty() { return onDuty; }
}
