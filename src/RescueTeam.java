
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

final class RescueTeam {
    private final String id;
    private final Set<String> members;
    private final Set<Incident$AnimalType> animals;
    private final Set<String> skills;
    private final Set<String> equipment;
    private final String area;
    private final int capacity;
    private final boolean onDuty;

    RescueTeam(String var1, Set<String> var2, Set<Incident$AnimalType> var3, Set<String> var4, Set<String> var5, String var6, int var7, boolean var8) {
        this.id = Inputs.required(var1, "Team ID").toUpperCase(Locale.ROOT);
        if (!this.id.matches("[A-Z0-9][A-Z0-9_-]*")) {
            throw new IllegalArgumentException("Team ID can use letters, digits, hyphens and underscores.");
        } else if (!var2.isEmpty() && !var3.isEmpty()) {
            this.members = Set.copyOf(var2);
            this.animals = Set.copyOf(var3);
            this.skills = Set.copyOf(var4);
            this.equipment = Set.copyOf(var5);
            this.area = Inputs.required(var6, "Team service area");
            this.capacity = Inputs.positiveInt(Integer.toString(var7), "Team capacity");
            this.onDuty = var8;
        } else {
            throw new IllegalArgumentException("A team needs at least one member and one animal category.");
        }
    }

    static Set<Incident$AnimalType> parseAnimals(String var0) {
        LinkedHashSet var1 = new LinkedHashSet();

        for(String var3 : Inputs.list(var0, "Animal category", false)) {
            var1.add((Incident$AnimalType)Inputs.option(var3, Incident$AnimalType.class, "animal category"));
        }

        return var1;
    }

    RescueTeam withDuty(boolean var1) {
        return new RescueTeam(this.id, this.members, this.animals, this.skills, this.equipment, this.area, this.capacity, var1);
    }

    String status(int var1) {
        if (!this.onDuty) {
            return "Unavailable";
        } else {
            return var1 == 0 ? "Available" : "Assigned";
        }
    }

    String id() {
        return this.id;
    }

    Set<String> members() {
        return this.members;
    }

    Set<Incident$AnimalType> animals() {
        return this.animals;
    }

    Set<String> skills() {
        return this.skills;
    }

    Set<String> equipment() {
        return this.equipment;
    }

    String area() {
        return this.area;
    }

    int capacity() {
        return this.capacity;
    }

    boolean onDuty() {
        return this.onDuty;
    }
}
