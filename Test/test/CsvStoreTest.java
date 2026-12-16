import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class CsvStoreTest {
    @TempDir
    Path directory;

    @Test
    void missingCsvFilesLoadAsEmptyLists() throws IOException {
        CsvStore store = new CsvStore(directory);
        assertTrue(store.loadIncidents().isEmpty());
        assertTrue(store.loadTeams().isEmpty());
    }

    @Test
    void incidentRoundTripPreservesCommasQuotesAndUnicode() throws IOException {
        CsvStore store = new CsvStore(directory);
        String location = "Café, \"North\"";
        Incident incident = new Incident(4, Incident.AnimalType.REPTILE, Incident.Condition.TRAPPED,
                location, 2, true, Incident.Risk.MEDIUM, Set.of("climbing", "capture"), Set.of("rope"),
                "demo@example.org", Incident.Status.ASSIGNED, "T1");
        store.saveIncidents(List.of(incident));
        Incident loaded = store.loadIncidents().get(0);
        assertEquals(4, loaded.id());
        assertEquals(Incident.AnimalType.REPTILE, loaded.animal());
        assertEquals(Incident.Condition.TRAPPED, loaded.condition());
        assertEquals(location, loaded.location());
        assertEquals(2, loaded.animalCount());
        assertTrue(loaded.immediateDanger());
        assertEquals(Incident.Risk.MEDIUM, loaded.risk());
        assertEquals(Set.of("climbing", "capture"), loaded.skills());
        assertEquals(Set.of("rope"), loaded.equipment());
        assertEquals("demo@example.org", loaded.contact());
        assertEquals(Incident.Status.ASSIGNED, loaded.status());
        assertEquals("T1", loaded.teamId());
    }

    @Test
    void loadsTeamFieldsAndLeavesOnlyTheCurrentRecordsAfterSavingAgain() throws IOException {
        CsvStore store = new CsvStore(directory);
        RescueTeam team = RescueTestData.birdTeam("T1", "North", 3, false);
        store.saveTeams(List.of(team, RescueTestData.birdTeam("T2", "South", 1, true)));
        store.saveTeams(List.of(team));
        List<RescueTeam> teams = store.loadTeams();
        assertEquals(1, teams.size());
        RescueTeam loaded = teams.get(0);
        assertEquals("T1", loaded.id());
        assertEquals(Set.of("Alex"), loaded.members());
        assertEquals(Set.of(Incident.AnimalType.BIRD), loaded.animals());
        assertEquals(Set.of("climbing"), loaded.skills());
        assertEquals(Set.of("rope"), loaded.equipment());
        assertEquals("North", loaded.area());
        assertEquals(3, loaded.capacity());
        assertFalse(loaded.onDuty());
    }

    @Test
    void rejectsAnUnexpectedHeader() throws IOException {
        Files.writeString(directory.resolve("incidents.csv"), "wrong,header\n");
        IOException error = assertThrows(IOException.class, () -> new CsvStore(directory).loadIncidents());
        assertTrue(error.getMessage().contains("invalid or missing CSV header"));
    }

    @Test
    void reportsTheFileAndLineForAnInvalidRow() throws IOException {
        CsvStore store = new CsvStore(directory);
        store.saveIncidents(List.of());
        Path file = directory.resolve("incidents.csv");
        String header = Files.readString(file);
        Files.writeString(file, header + "\"unclosed\n");
        IOException quoteError = assertThrows(IOException.class, store::loadIncidents);
        assertTrue(quoteError.getMessage().contains("incidents.csv, line 2"));
        assertTrue(quoteError.getMessage().contains("Unclosed CSV quote"));
        Files.writeString(file, header + "1,bird\n");
        IOException columnError = assertThrows(IOException.class, store::loadIncidents);
        assertTrue(columnError.getMessage().contains("Expected 12 columns"));
    }

    @Test
    void reportHasCompletedAndPendingGroupsAndPriorityColumns() throws IOException {
        CsvStore store = new CsvStore(directory);
        Incident completed = RescueTestData.birdIncident(1).withStatus(Incident.Status.COMPLETED, "T1");
        Path report = store.saveReport(List.of(completed, RescueTestData.birdIncident(2)),
                new StandardPriorityCalculator());
        assertEquals(directory.resolve("rescue-report.csv"), report);
        List<String> lines = Files.readAllLines(report);
        assertEquals("id,animal,location,group,status,priority,score,team", lines.get(0));
        assertTrue(lines.get(1).contains("\"Completed\",\"Completed\",\"Medium\",\"5\",\"T1\""));
        assertTrue(lines.get(2).contains("\"Pending\",\"Pending Assignment\",\"Medium\",\"5\""));
        assertEquals(3, lines.size());
    }
}
