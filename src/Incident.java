
import java.util.Set;

final class Incident {
    private final int id;
    private final AnimalType animal;
    private final Condition condition;
    private final String location;
    private final int animalCount;
    private final boolean immediateDanger;
    private final Risk risk;
    private final Set<String> skills;
    private final Set<String> equipment;
    private final String contact;
    private final Status status;
    private final String teamId;

    Incident(int var1, AnimalType var2, Condition var3, String var4, int var5, boolean var6, Risk var7, Set<String> var8, Set<String> var9, String var10, Status var11, String var12) {
        this.id = Inputs.positiveInt(Integer.toString(var1), "Incident ID");
        this.animal = var2;
        this.condition = var3;
        this.location = Inputs.required(var4, "Location");
        this.animalCount = Inputs.positiveInt(Integer.toString(var5), "Animal count");
        this.immediateDanger = var6;
        this.risk = var7;
        this.skills = Set.copyOf(var8);
        this.equipment = Set.copyOf(var9);
        this.contact = Inputs.required(var10, "Reporter contact");
        this.status = var11;
        this.teamId = var12;
        if (var11 == Incident.Status.PENDING_ASSIGNMENT != var12.isEmpty()) {
            throw new IllegalArgumentException("Incident status and team ID do not agree.");
        }
    }

    Incident withStatus(Status var1, String var2) {
        return new Incident(this.id, this.animal, this.condition, this.location, this.animalCount, this.immediateDanger, this.risk, this.skills, this.equipment, this.contact, var1, var2);
    }

    boolean isActive() {
        return this.status == Incident.Status.ASSIGNED || this.status == Incident.Status.IN_PROGRESS;
    }

    int id() {
        return this.id;
    }

    AnimalType animal() {
        return this.animal;
    }

    Condition condition() {
        return this.condition;
    }

    String location() {
        return this.location;
    }

    int animalCount() {
        return this.animalCount;
    }

    boolean immediateDanger() {
        return this.immediateDanger;
    }

    Risk risk() {
        return this.risk;
    }

    Set<String> skills() {
        return this.skills;
    }

    Set<String> equipment() {
        return this.equipment;
    }

    String contact() {
        return this.contact;
    }

    Status status() {
        return this.status;
    }

    String teamId() {
        return this.teamId;
    }

    static enum AnimalType {
        BIRD,
        REPTILE,
        MAMMAL;
    }

    static enum Condition {
        INJURED,
        TRAPPED,
        DISPLACED,
        ABANDONED;
    }

    static enum Risk {
        LOW,
        MEDIUM,
        HIGH;
    }

    static enum Status {
        PENDING_ASSIGNMENT("Pending Assignment"),
        ASSIGNED("Assigned"),
        IN_PROGRESS("In Progress"),
        COMPLETED("Completed");

        private final String label;

        private Status(String var3) {
            this.label = var3;
        }

        public String toString() {
            return this.label;
        }
    }
}
