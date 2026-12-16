import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;

import static org.junit.jupiter.api.Assertions.*;

@ResourceLock("console streams")
class MainTest {
    @TempDir
    Path directory;

    @Test
    void reporterSeesOnlyReportingAndCannotRunTheExportOption() {
        String output = run("invalid", "3", "10", "0");
        assertTrue(output.contains("Choose role 1, 2 or 3."));
        assertTrue(output.contains("1. Report an incident"));
        assertTrue(output.contains("Choose one of the options shown in your menu."));
        assertFalse(output.contains("10. Export"));
        assertFalse(output.contains("Report saved to"));
        assertTrue(output.contains("Goodbye."));
    }

    @Test
    void rescueTeamCanListAndViewIncidents() throws Exception {
        new CsvStore(directory).saveIncidents(List.of(RescueTestData.birdIncident(1)));
        String output = run("1", "2", "3", "1", "0");
        assertTrue(output.contains("8. Update incident status"));
        assertFalse(output.contains("4. Register a rescue team"));
        assertTrue(output.contains("#1 | BIRD | North"));
        assertTrue(output.contains("Reporter contact: demo@example.org"));
    }

    @Test
    void coordinatorCanSearchAndExport() throws Exception {
        new CsvStore(directory).saveIncidents(List.of(RescueTestData.birdIncident(1)));
        String output = run("2", "9", "10", "0");
        assertTrue(output.contains("4. Register a rescue team"));
        assertFalse(output.contains("1. Report an incident"));
        assertTrue(output.contains("Incident 1 | Worker:"));
        assertTrue(output.contains("Report saved to"));
        assertTrue(directory.resolve("rescue-report.csv").toFile().isFile());
    }

    @Test
    void invalidIncidentAnswerRepeatsOnlyThatQuestionAndRetainsPreviousAnswers() throws Exception {
        String output = run("3", "1", "bird", "injured", "North park", "0", "2", "no", "low",
                "", "", "demo@example.org", "0");
        assertEquals(2, occurrences(output, "Number of animals: "));
        assertEquals(1, occurrences(output, "Approximate location or district: "));
        assertTrue(output.contains("Animal count must be a positive whole number."));
        List<Incident> saved = new CsvStore(directory).loadIncidents();
        assertEquals(1, saved.size());
        assertEquals("North park", saved.get(0).location());
        assertEquals(2, saved.get(0).animalCount());
    }

    @Test
    void invalidAndDuplicateTeamIdsRepeatAndInvalidCapacityRetainsEarlierAnswers() throws Exception {
        CsvStore store = new CsvStore(directory);
        store.saveTeams(List.of(RescueTestData.birdTeam("TAKEN", "North", 1, true)));
        String output = run("2", "4", "taken", "bad id", "new-team", "Alex; Sam", "bird", "", "",
                "East park", "0", "3", "yes", "0");
        assertTrue(output.contains("Team ID TAKEN already exists."));
        assertEquals(3, occurrences(output, "Team ID: "));
        assertEquals(2, occurrences(output, "Maximum simultaneous incidents: "));
        assertEquals(1, occurrences(output, "Team service area or district: "));
        List<RescueTeam> saved = store.loadTeams();
        assertEquals(2, saved.size());
        RescueTeam registered = saved.get(1);
        assertEquals("NEW-TEAM", registered.id());
        assertEquals("East park", registered.area());
        assertEquals(3, registered.capacity());
    }

    @Test
    void endingInputDuringAFormExitsWithoutSavingAPartialIncident() throws Exception {
        String output = run("3", "1", "bird", "injured");
        assertTrue(output.contains("Input ended. Goodbye."));
        assertTrue(new CsvStore(directory).loadIncidents().isEmpty());
    }

    private String run(String... answers) {
        InputStream originalInput = System.in;
        PrintStream originalOutput = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream captured = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            String input = String.join("\n", answers) + "\n";
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(captured);
            Main.main(new String[]{directory.toString()});
        } finally {
            System.setIn(originalInput);
            System.setOut(originalOutput);
        }
        return output.toString(StandardCharsets.UTF_8);
    }

    private int occurrences(String output, String text) {
        return output.split(java.util.regex.Pattern.quote(text), -1).length - 1;
    }
}
