import java.util.Set;

final class RescueTestData {
    private RescueTestData() {
    }

    static Incident birdIncident(int id) {
        return new Incident(id, Incident.AnimalType.BIRD, Incident.Condition.INJURED, "North",
                1, false, Incident.Risk.LOW, Set.of("climbing"), Set.of("rope"),
                "demo@example.org", Incident.Status.PENDING_ASSIGNMENT, "");
    }

    static RescueTeam birdTeam(String id, String area, int capacity, boolean onDuty) {
        return new RescueTeam(id, Set.of("Alex"), Set.of(Incident.AnimalType.BIRD),
                Set.of("climbing"), Set.of("rope"), area, capacity, onDuty);
    }
}
