import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class RescueServiceTest {
    @TempDir
    Path directory;

    private CsvStore store;
    private RescueService service;

    @BeforeEach
    void setUp() throws IOException {
        store = new CsvStore(directory);
        service = new RescueService(store, new StandardPriorityCalculator());
    }

    @Test
    void allocatesSequentialIdsAndPreservesThemAcrossRestarts() throws IOException {
        assertEquals(1, service.nextIncidentId());
        service.addIncident(RescueTestData.birdIncident(1));
        service.addTeam(RescueTestData.birdTeam("T1", "North", 1, true));
        assertThrows(IllegalArgumentException.class, () -> service.addIncident(RescueTestData.birdIncident(1)));
        assertThrows(IllegalArgumentException.class,
                () -> service.addTeam(RescueTestData.birdTeam("t1", "North", 1, true)));
        RescueService reloaded = new RescueService(store, new StandardPriorityCalculator());
        assertEquals(2, reloaded.nextIncidentId());
        assertEquals(1, reloaded.incident(1).id());
        assertEquals("T1", reloaded.teams().get(0).id());
    }

    @Test
    void rejectsDuplicateIncidentIdsInExistingCsv() throws IOException {
        store.saveIncidents(List.of(RescueTestData.birdIncident(1), RescueTestData.birdIncident(1)));
        IOException error = assertThrows(IOException.class,
                () -> new RescueService(store, new StandardPriorityCalculator()));
        assertTrue(error.getMessage().contains("duplicate incident ID 1"));
    }

    @Test
    void rejectsAnExistingAssignmentWithAnUnknownTeam() throws IOException {
        store.saveIncidents(List.of(RescueTestData.birdIncident(1)
                .withStatus(Incident.Status.ASSIGNED, "MISSING")));
        IOException error = assertThrows(IOException.class,
                () -> new RescueService(store, new StandardPriorityCalculator()));
        assertTrue(error.getMessage().contains("unknown team"));
    }

    @Test
    void sortsIncidentsByPriorityAndThenById() throws IOException {
        service.addIncident(RescueTestData.birdIncident(1));
        service.addIncident(criticalBirdIncident(2));
        service.addIncident(RescueTestData.birdIncident(3));
        assertEquals(List.of(2, 1, 3), service.orderedIncidents().stream().map(Incident::id).toList());
        assertEquals("Critical (14)", service.priority(service.incident(2)));
    }

    @Test
    void ranksEligibleTeamsByAreaThenWorkloadThenId() throws IOException {
        service.addIncident(RescueTestData.birdIncident(1));
        service.addIncident(RescueTestData.birdIncident(2));
        service.addTeam(RescueTestData.birdTeam("A-FAR", "South", 2, true));
        service.addTeam(RescueTestData.birdTeam("B-LOCAL", "north", 2, true));
        service.addTeam(RescueTestData.birdTeam("C-LOCAL", "North", 2, true));
        service.addTeam(RescueTestData.birdTeam("D-LOCAL", "North", 2, true));
        service.addTeam(RescueTestData.birdTeam("E-OFF", "North", 2, false));
        service.addTeam(new RescueTeam("F-NOROPE", Set.of("Sam"), Set.of(Incident.AnimalType.BIRD),
                Set.of("climbing"), Set.of(), "North", 1, true));
        service.assign(1, "B-LOCAL");
        List<RescueService.TeamMatch> matches = service.matchesFor(2);
        assertEquals(List.of("C-LOCAL", "D-LOCAL", "B-LOCAL", "A-FAR"),
                matches.stream().map(match -> match.team().id()).toList());
        assertEquals(1, matches.get(2).workload());
        assertFalse(matches.get(3).local());
    }

    @Test
    void rejectsUnavailableIncompatibleAndFullTeams() throws IOException {
        service.addIncident(RescueTestData.birdIncident(1));
        service.addIncident(RescueTestData.birdIncident(2));
        service.addTeam(RescueTestData.birdTeam("OFF", "North", 1, false));
        service.addTeam(RescueTestData.birdTeam("T1", "North", 1, true));
        service.addTeam(new RescueTeam("WRONG-ANIMAL", Set.of("Sam"), Set.of(Incident.AnimalType.REPTILE),
                Set.of("climbing"), Set.of("rope"), "North", 1, true));
        service.addTeam(new RescueTeam("NO-SKILL", Set.of("Sam"), Set.of(Incident.AnimalType.BIRD),
                Set.of(), Set.of("rope"), "North", 1, true));
        service.addTeam(new RescueTeam("NO-EQUIPMENT", Set.of("Sam"), Set.of(Incident.AnimalType.BIRD),
                Set.of("climbing"), Set.of(), "North", 1, true));
        assertAssignmentRejected("OFF", "unavailable");
        assertAssignmentRejected("WRONG-ANIMAL", "animal category");
        assertAssignmentRejected("NO-SKILL", "rescue skill");
        assertAssignmentRejected("NO-EQUIPMENT", "equipment");
        service.assign(2, "T1");
        assertAssignmentRejected("T1", "at capacity");
        assertEquals(Incident.Status.PENDING_ASSIGNMENT, service.incident(1).status());
        assertTrue(service.matchesFor(1).isEmpty());
    }

    @Test
    void tracksAssignmentsStatusAndDutyAcrossRestarts() throws IOException {
        service.addIncident(RescueTestData.birdIncident(1));
        service.addTeam(RescueTestData.birdTeam("T1", "North", 1, true));
        assertThrows(IllegalArgumentException.class, () -> service.updateStatus(1, Incident.Status.COMPLETED));
        service.assign(1, " t1 ");
        assertEquals(1, service.workload("T1"));
        assertThrows(IllegalArgumentException.class, () -> service.changeDuty("T1", false));
        service.updateStatus(1, Incident.Status.IN_PROGRESS);
        service.updateStatus(1, Incident.Status.PENDING_ASSIGNMENT);
        assertEquals("", service.incident(1).teamId());
        assertEquals(0, service.workload("T1"));
        service.assign(1, "T1");
        service.updateStatus(1, Incident.Status.COMPLETED);
        service.changeDuty("T1", false);
        RescueService reloaded = new RescueService(store, new StandardPriorityCalculator());
        assertEquals(Incident.Status.COMPLETED, reloaded.incident(1).status());
        assertEquals("T1", reloaded.incident(1).teamId());
        assertEquals(0, reloaded.workload("T1"));
        assertFalse(reloaded.teams().get(0).onDuty());
    }

    @Test
    @Timeout(10)
    void searchesPendingIncidentsOnWorkersAndKeepsPriorityOrder() throws Exception {
        assertTrue(service.searchPendingConcurrently().isEmpty());
        service.addIncident(RescueTestData.birdIncident(1));
        service.addIncident(criticalBirdIncident(2));
        service.addIncident(RescueTestData.birdIncident(3));
        service.addTeam(RescueTestData.birdTeam("T1", "North", 2, true));
        service.assign(3, "T1");
        List<RescueService.SearchResult> results = service.searchPendingConcurrently();
        assertEquals(List.of(2, 1), results.stream().map(RescueService.SearchResult::incidentId).toList());
        for (RescueService.SearchResult result : results) {
            assertNotEquals(Thread.currentThread().getName(), result.worker());
            assertEquals("T1", result.teams().get(0).team().id());
        }
    }

    @Test
    void reportsIncidentsInPriorityOrder() throws IOException {
        service.addIncident(RescueTestData.birdIncident(1));
        service.addIncident(criticalBirdIncident(2));
        List<String> report = Files.readAllLines(service.generateReport());
        assertTrue(report.get(1).startsWith("\"2\","));
        assertTrue(report.get(2).startsWith("\"1\","));
    }

    @Test
    void failedSaveLeavesInMemoryDataAndIdAvailableForRetry() throws IOException {
        Path destination = directory.resolve("incidents.csv");
        Files.createDirectory(destination);
        Files.writeString(destination.resolve("keep.txt"), "Block a file replacing this directory.");
        assertThrows(IOException.class, () -> service.addIncident(RescueTestData.birdIncident(1)));
        assertTrue(service.orderedIncidents().isEmpty());
        assertEquals(1, service.nextIncidentId());
        Files.delete(destination.resolve("keep.txt"));
        Files.delete(destination);
        service.addIncident(RescueTestData.birdIncident(1));
        assertEquals(2, service.nextIncidentId());
    }

    private void assertAssignmentRejected(String id, String reason) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service.assign(1, id));
        assertTrue(error.getMessage().contains(reason), error::getMessage);
    }

    private Incident criticalBirdIncident(int id) {
        return new Incident(id, Incident.AnimalType.BIRD, Incident.Condition.INJURED, "North",
                1, true, Incident.Risk.HIGH, Set.of("climbing"), Set.of("rope"),
                "demo@example.org", Incident.Status.PENDING_ASSIGNMENT, "");
    }
}
