import java.util.Set;

final class Incident {
    enum AnimalType { BIRD, REPTILE, MAMMAL }
    enum Condition { INJURED, TRAPPED, DISPLACED, ABANDONED }
    enum Risk { LOW, MEDIUM, HIGH }

    enum Status {
        PENDING_ASSIGNMENT("Pending Assignment"),
        ASSIGNED("Assigned"),
        IN_PROGRESS("In Progress"),
        COMPLETED("Completed");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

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

    Incident(int id, AnimalType animal, Condition condition, String location, int animalCount,
             boolean immediateDanger, Risk risk, Set<String> skills, Set<String> equipment,
             String contact, Status status, String teamId) {
        this.id = Inputs.positiveInt(Integer.toString(id), "Incident ID");
        this.animal = animal;
        this.condition = condition;
        this.location = Inputs.required(location, "Location");
        this.animalCount = Inputs.positiveInt(Integer.toString(animalCount), "Animal count");
        this.immediateDanger = immediateDanger;
        this.risk = risk;
        this.skills = Set.copyOf(skills);
        this.equipment = Set.copyOf(equipment);
        this.contact = Inputs.required(contact, "Reporter contact");
        this.status = status;
        this.teamId = teamId;
        if ((status == Status.PENDING_ASSIGNMENT) != teamId.isEmpty()) {
            throw new IllegalArgumentException("Incident status and team ID do not agree.");
        }
    }

    Incident withStatus(Status newStatus, String newTeamId) {
        return new Incident(id, animal, condition, location, animalCount, immediateDanger, risk,
                skills, equipment, contact, newStatus, newTeamId);
    }

    boolean isActive() {
        return status == Status.ASSIGNED || status == Status.IN_PROGRESS;
    }

    int id() { return id; }
    AnimalType animal() { return animal; }
    Condition condition() { return condition; }
    String location() { return location; }
    int animalCount() { return animalCount; }
    boolean immediateDanger() { return immediateDanger; }
    Risk risk() { return risk; }
    Set<String> skills() { return skills; }
    Set<String> equipment() { return equipment; }
    String contact() { return contact; }
    Status status() { return status; }
    String teamId() { return teamId; }
}
