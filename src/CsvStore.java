import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;

final class CsvStore {
    private static final String INCIDENTS = "incidents.csv";
    private static final String TEAMS = "teams.csv";
    private static final List<String> INCIDENT_HEADER = List.of("id", "animal", "condition",
            "location", "count", "danger", "risk", "skills", "equipment", "contact", "status", "team");
    private static final List<String> TEAM_HEADER = List.of("id", "members", "animals",
            "skills", "equipment", "area", "capacity", "on_duty");
    private final Path directory;

    CsvStore(Path directory) {
        this.directory = directory.toAbsolutePath();
    }

    List<Incident> loadIncidents() throws IOException {
        return read(INCIDENTS, INCIDENT_HEADER, row -> new Incident(
                Inputs.positiveInt(row.get(0), "Incident ID"),
                Inputs.option(row.get(1), Incident.AnimalType.class, "animal type"),
                Inputs.option(row.get(2), Incident.Condition.class, "condition"),
                row.get(3), Inputs.positiveInt(row.get(4), "Animal count"),
                Inputs.yesNo(row.get(5), "Immediate danger"),
                Inputs.option(row.get(6), Incident.Risk.class, "location risk"),
                Inputs.keywords(row.get(7), "Required skill"),
                Inputs.keywords(row.get(8), "Required equipment"),
                row.get(9), Inputs.option(row.get(10), Incident.Status.class, "incident status"),
                row.get(11).strip().toUpperCase(Locale.ROOT)));
    }

    List<RescueTeam> loadTeams() throws IOException {
        return read(TEAMS, TEAM_HEADER, row -> new RescueTeam(row.get(0),
                Inputs.list(row.get(1), "Team member", false), RescueTeam.parseAnimals(row.get(2)),
                Inputs.keywords(row.get(3), "Rescue skill"), Inputs.keywords(row.get(4), "Equipment"),
                row.get(5), Inputs.positiveInt(row.get(6), "Team capacity"),
                Inputs.yesNo(row.get(7), "On duty")));
    }

    void saveIncidents(Collection<Incident> incidents) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        for (Incident i : incidents) {
            rows.add(List.of(Integer.toString(i.id()), i.animal().name(), i.condition().name(),
                    i.location(), Integer.toString(i.animalCount()), yesNo(i.immediateDanger()),
                    i.risk().name(), joined(i.skills()), joined(i.equipment()), i.contact(),
                    i.status().name(), i.teamId()));
        }
        write(INCIDENTS, INCIDENT_HEADER, rows);
    }

    void saveTeams(Collection<RescueTeam> teams) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        for (RescueTeam t : teams) {
            rows.add(List.of(t.id(), joined(t.members()), joined(t.animals()), joined(t.skills()),
                    joined(t.equipment()), t.area(), Integer.toString(t.capacity()), yesNo(t.onDuty())));
        }
        write(TEAMS, TEAM_HEADER, rows);
    }

    Path saveReport(List<Incident> incidents, PriorityCalculator priorities) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        for (Incident i : incidents) {
            int score = priorities.score(i);
            rows.add(List.of(Integer.toString(i.id()), i.animal().name(), i.location(),
                    i.status() == Incident.Status.COMPLETED ? "Completed" : "Pending",
                    i.status().toString(), priorities.label(score), Integer.toString(score), i.teamId()));
        }
        return write("rescue-report.csv",
                List.of("id", "animal", "location", "group", "status", "priority", "score", "team"), rows);
    }

    private <T> List<T> read(String name, List<String> header,
                             Function<List<String>, T> toRecord) throws IOException {
        Path file = directory.resolve(name);
        List<T> records = new ArrayList<>();
        if (Files.notExists(file)) {
            return records;
        }
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line = reader.readLine();
            try {
                if (line == null || !parse(line.replaceFirst("^\uFEFF", "")).equals(header)) {
                    throw new IllegalArgumentException("Unexpected column names.");
                }
            } catch (IllegalArgumentException e) {
                throw new IOException(name + ": invalid or missing CSV header. " + e.getMessage(), e);
            }
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                try {
                    List<String> values = parse(line);
                    if (values.size() != header.size()) {
                        throw new IllegalArgumentException("Expected " + header.size() + " columns.");
                    }
                    records.add(toRecord.apply(values));
                } catch (IllegalArgumentException e) {
                    throw new IOException(name + ", line " + lineNumber + ": " + e.getMessage(), e);
                }
            }
        }
        return records;
    }

    private Path write(String name, List<String> header, List<List<String>> rows) throws IOException {
        Files.createDirectories(directory);
        Path target = directory.resolve(name);
        Path temporary = Files.createTempFile(directory, name, ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                writer.write(String.join(",", header));
                writer.newLine();
                for (List<String> row : rows) {
                    writer.write(row.stream().map(CsvStore::quote).collect(Collectors.joining(",")));
                    writer.newLine();
                }
            }
            // Publish a complete CSV only after all rows have been written.
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
        return target;
    }

    private static List<String> parse(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean closedQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                    closedQuote = true;
                } else {
                    field.append(c);
                }
            } else if (c == ',') {
                fields.add(field.toString());
                field.setLength(0);
                closedQuote = false;
            } else if (c == '"' && field.length() == 0 && !closedQuote) {
                quoted = true;
            } else if (c == '"' || closedQuote) {
                throw new IllegalArgumentException("Invalid CSV quote.");
            } else {
                field.append(c);
            }
        }
        if (quoted) {
            throw new IllegalArgumentException("Unclosed CSV quote.");
        }
        fields.add(field.toString());
        return fields;
    }

    private static String quote(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static String yesNo(boolean value) {
        return value ? "yes" : "no";
    }

    private static String joined(Collection<?> values) {
        return values.stream().map(Object::toString).sorted().collect(Collectors.joining(";"));
    }
}