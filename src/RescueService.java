import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class RescueService {
    record TeamMatch(RescueTeam team, int workload, boolean local) { }
    record SearchResult(int incidentId, String worker, List<TeamMatch> teams) { }

    private final Map<Integer, Incident> incidents = new LinkedHashMap<>();
    private final Map<String, RescueTeam> teams = new LinkedHashMap<>();
    private final CsvStore store;
    private final PriorityCalculator priorities;
    private long nextId = 1;

    RescueService(CsvStore store, PriorityCalculator priorities) throws IOException {
        this.store = store;
        this.priorities = priorities;
        for (RescueTeam team : store.loadTeams()) {
            if (teams.putIfAbsent(team.id(), team) != null) {
                throw new IOException("teams.csv: duplicate team ID " + team.id());
            }
        }
        for (Incident incident : store.loadIncidents()) {
            if (incidents.putIfAbsent(incident.id(), incident) != null) {
                throw new IOException("incidents.csv: duplicate incident ID " + incident.id());
            }
            nextId = Math.max(nextId, (long) incident.id() + 1);
        }
        validateAssignments();
    }

    private void validateAssignments() throws IOException {
        for (Incident i : incidents.values()) {
            if (i.teamId().isEmpty()) {
                continue;
            }
            RescueTeam team = teams.get(i.teamId());
            if (team == null) {
                throw new IOException("Incident " + i.id() + " references an unknown team.");
            }
            if (i.isActive() && (!team.onDuty() || workload(team.id()) > team.capacity()
                    || !qualified(i, team))) {
                throw new IOException("Invalid active assignment for incident " + i.id() + ".");
            }
        }
    }

    int nextIncidentId() {
        if (nextId > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("No more incident IDs are available.");
        }
        return (int) nextId;
    }

    void addIncident(Incident incident) throws IOException {
        if (incident.id() != nextIncidentId() || incidents.containsKey(incident.id())) {
            throw new IllegalArgumentException("Invalid or duplicate incident ID.");
        }
        if (incident.status() != Incident.Status.PENDING_ASSIGNMENT) {
            throw new IllegalArgumentException("New incidents must be pending assignment.");
        }
        saveIncident(incident);
        nextId++;
    }

    void addTeam(RescueTeam team) throws IOException {
        if (teams.containsKey(team.id())) {
            throw new IllegalArgumentException("Team ID " + team.id() + " already exists.");
        }
        saveTeam(team);
    }

    void changeDuty(String teamId, boolean onDuty) throws IOException {
        RescueTeam team = team(teamId);
        if (!onDuty && workload(team.id()) > 0) {
            throw new IllegalArgumentException("Return or complete the team's active assignments first.");
        }
        saveTeam(team.withDuty(onDuty));
    }

    Incident incident(int id) {
        Incident incident = incidents.get(id);
        if (incident == null) {
            throw new IllegalArgumentException("Incident " + id + " does not exist.");
        }
        return incident;
    }

    private RescueTeam team(String id) {
        RescueTeam team = teams.get(id.strip().toUpperCase(Locale.ROOT));
        if (team == null) {
            throw new IllegalArgumentException("Team " + id + " does not exist.");
        }
        return team;
    }

    int workload(String teamId) {
        int count = 0;
        for (Incident incident : incidents.values()) {
            if (incident.isActive() && incident.teamId().equals(teamId)) {
                count++;
            }
        }
        return count;
    }

    List<RescueTeam> teams() {
        return List.copyOf(teams.values());
    }

    List<Incident> orderedIncidents() {
        List<Incident> ordered = new ArrayList<>(incidents.values());
        ordered.sort(Comparator.comparingInt(priorities::score).reversed()
                .thenComparingInt(Incident::id));
        return ordered;
    }

    String priority(Incident incident) {
        int score = priorities.score(incident);
        return priorities.label(score) + " (" + score + ")";
    }

    List<TeamMatch> matchesFor(int id) {
        Incident incident = incident(id);
        if (incident.status() != Incident.Status.PENDING_ASSIGNMENT) {
            throw new IllegalArgumentException("Only pending incidents can be matched.");
        }
        List<TeamMatch> matches = new ArrayList<>();
        for (RescueTeam team : teams.values()) {
            int active = workload(team.id());
            if (team.onDuty() && active < team.capacity() && qualified(incident, team)) {
                boolean local = team.area().equalsIgnoreCase(incident.location());
                matches.add(new TeamMatch(team, active, local));
            }
        }
        matches.sort(Comparator.comparing(TeamMatch::local).reversed()
                .thenComparingInt(TeamMatch::workload)
                .thenComparing(match -> match.team().id()));
        return matches;
    }

    private boolean qualified(Incident incident, RescueTeam team) {
        return team.animals().contains(incident.animal())
                && team.skills().containsAll(incident.skills())
                && team.equipment().containsAll(incident.equipment());
    }

    void assign(int id, String teamId) throws IOException {
        Incident incident = incident(id);
        RescueTeam team = team(teamId);
        if (incident.status() != Incident.Status.PENDING_ASSIGNMENT) {
            throw new IllegalArgumentException("Only pending incidents can be assigned.");
        }
        if (!team.onDuty()) {
            throw new IllegalArgumentException("Team " + team.id() + " is unavailable.");
        }
        if (workload(team.id()) >= team.capacity()) {
            throw new IllegalArgumentException("Team " + team.id() + " is at capacity.");
        }
        if (!team.animals().contains(incident.animal())) {
            throw new IllegalArgumentException("The team cannot handle this animal category.");
        }
        if (!team.skills().containsAll(incident.skills())) {
            throw new IllegalArgumentException("The team lacks a required rescue skill.");
        }
        if (!team.equipment().containsAll(incident.equipment())) {
            throw new IllegalArgumentException("The team lacks required equipment.");
        }
        saveIncident(incident.withStatus(Incident.Status.ASSIGNED, team.id()));
    }

    void updateStatus(int id, Incident.Status target) throws IOException {
        Incident current = incident(id);
        boolean allowed = switch (current.status()) {
            case ASSIGNED -> target == Incident.Status.IN_PROGRESS || target == Incident.Status.COMPLETED
                    || target == Incident.Status.PENDING_ASSIGNMENT;
            case IN_PROGRESS -> target == Incident.Status.COMPLETED || target == Incident.Status.PENDING_ASSIGNMENT;
            case PENDING_ASSIGNMENT, COMPLETED -> false;
        };
        if (!allowed) {
            throw new IllegalArgumentException("Cannot move from " + current.status() + " to " + target + ".");
        }
        String teamId = target == Incident.Status.PENDING_ASSIGNMENT ? "" : current.teamId();
        saveIncident(current.withStatus(target, teamId));
    }

    List<SearchResult> searchPendingConcurrently() throws InterruptedException, ExecutionException {
        List<Incident> pending = orderedIncidents().stream()
                .filter(i -> i.status() == Incident.Status.PENDING_ASSIGNMENT).toList();
        if (pending.isEmpty()) {
            return List.of();
        }
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            List<Future<SearchResult>> tasks = new ArrayList<>();
            // The menu waits here, so the workers only read stable incident and team data.
            for (Incident incident : pending) {
                tasks.add(workers.submit(() -> new SearchResult(incident.id(),
                        Thread.currentThread().getName(), matchesFor(incident.id()))));
            }
            List<SearchResult> results = new ArrayList<>();
            for (Future<SearchResult> task : tasks) {
                results.add(task.get());
            }
            return results;
        } finally {
            workers.shutdownNow();
        }
    }

    Path generateReport() throws IOException {
        return store.saveReport(orderedIncidents(), priorities);
    }

    private void saveIncident(Incident changed) throws IOException {
        Map<Integer, Incident> updated = new LinkedHashMap<>(incidents);
        updated.put(changed.id(), changed);
        store.saveIncidents(updated.values());
        incidents.put(changed.id(), changed);
    }

    private void saveTeam(RescueTeam changed) throws IOException {
        Map<String, RescueTeam> updated = new LinkedHashMap<>(teams);
        updated.put(changed.id(), changed);
        store.saveTeams(updated.values());
        teams.put(changed.id(), changed);
    }
}
