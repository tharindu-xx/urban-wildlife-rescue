import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InputsAndModelsTest {
    @Test
    void validatesRequiredTextAndWholeNumbers() {
        assertEquals("North", Inputs.required(" North ", "Location"));
        assertThrows(IllegalArgumentException.class, () -> Inputs.required(" ", "Location"));
        assertThrows(IllegalArgumentException.class, () -> Inputs.required("North\nSouth", "Location"));
        assertEquals(3, Inputs.positiveInt(" 3 ", "Animal count"));
        for (String invalid : new String[]{"0", "-1", "cat", "1.5", "2147483648"}) {
            assertThrows(IllegalArgumentException.class, () -> Inputs.positiveInt(invalid, "Animal count"), invalid);
        }
    }

    @Test
    void convertsYesNoAndOptionsWithoutCaseSensitivity() {
        assertTrue(Inputs.yesNo(" Y ", "Danger"));
        assertFalse(Inputs.yesNo("NO", "Danger"));
        assertThrows(IllegalArgumentException.class, () -> Inputs.yesNo("maybe", "Danger"));
        assertEquals(Incident.AnimalType.REPTILE,
                Inputs.option(" reptile ", Incident.AnimalType.class, "animal"));
        assertThrows(IllegalArgumentException.class,
                () -> Inputs.option("fish", Incident.AnimalType.class, "animal"));
    }

    @Test
    void normalizesKeywordsAndRejectsEmptyListEntries() {
        assertEquals(Set.of("climbing", "rope"), Inputs.keywords(" Climbing;ROPE;rope", "Equipment"));
        assertTrue(Inputs.keywords("", "Equipment").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> Inputs.keywords("rope;;net", "Equipment"));
        assertThrows(IllegalArgumentException.class, () -> Inputs.list("", "Member", false));
    }

    @Test
    void incidentStatusCopyPreservesTheOriginalAndEnforcesAssignmentConsistency() {
        Incident pending = RescueTestData.birdIncident(1);
        Incident assigned = pending.withStatus(Incident.Status.ASSIGNED, "TEAM1");
        assertFalse(pending.isActive());
        assertTrue(assigned.isActive());
        assertEquals("TEAM1", assigned.teamId());
        assertEquals(pending.contact(), assigned.contact());
        assertFalse(assigned.withStatus(Incident.Status.COMPLETED, "TEAM1").isActive());
        assertThrows(IllegalArgumentException.class, () -> pending.withStatus(Incident.Status.ASSIGNED, ""));
        assertThrows(IllegalArgumentException.class,
                () -> pending.withStatus(Incident.Status.PENDING_ASSIGNMENT, "TEAM1"));
    }

    @Test
    void teamNormalizesIdsAndReportsDutyAndWorkload() {
        RescueTeam team = RescueTestData.birdTeam(" north-1 ", "North", 2, true);
        assertEquals("NORTH-1", team.id());
        assertEquals("Available", team.status(0));
        assertEquals("Assigned", team.status(1));
        assertEquals("Unavailable", team.withDuty(false).status(0));
        assertTrue(team.onDuty());
        assertThrows(IllegalArgumentException.class, () -> RescueTeam.validateId("bad id"));
        assertThrows(IllegalArgumentException.class, () -> RescueTestData.birdTeam("A", "North", 0, true));
        assertThrows(IllegalArgumentException.class, () -> RescueTeam.parseAnimals("bird;fish"));
        assertEquals(Set.of(Incident.AnimalType.BIRD, Incident.AnimalType.REPTILE),
                RescueTeam.parseAnimals("bird;REPTILE"));
    }

    @Test
    void teamMakesADefensiveCopyOfItsMembers() {
        Set<String> members = new HashSet<>(Set.of("Alex"));
        RescueTeam team = new RescueTeam("T1", members, Set.of(Incident.AnimalType.BIRD),
                Set.of(), Set.of(), "North", 1, true);
        members.add("Taylor");
        assertEquals(Set.of("Alex"), team.members());
        assertThrows(UnsupportedOperationException.class, () -> team.members().add("Nila"));
    }
}
