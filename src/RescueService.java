import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class RescueService {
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

    private boolean qualified(Incident incident, RescueTeam team) {
        return team.animals().contains(incident.animal())
                && team.skills().containsAll(incident.skills())
                && team.equipment().containsAll(incident.equipment());
    }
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
