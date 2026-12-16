import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.List;
import java.util.concurrent.ExecutionException;

public final class Main {
    private record MenuOption(String number, String label) { }

    private final Scanner input;
    private final RescueService service;

    private Main(Scanner input, RescueService service) {
        this.input = input;
        this.service = service;
    }

    public static void main(String[] args) {
        if (args.length > 1) {
            System.err.println("Usage: java -cp build Main [data-directory]");
            System.exit(1);
        }
        try (Scanner input = new Scanner(System.in, StandardCharsets.UTF_8)) {
            Path directory = Path.of(args.length == 0 ? "data" : args[0]);
            PriorityCalculator priorities = new StandardPriorityCalculator();
            RescueService rescue = new RescueService(new CsvStore(directory), priorities);
            new Main(input, rescue).run();
        } catch (IOException | InvalidPathException e) {
            System.err.println("Cannot start: " + e.getMessage());
            System.exit(1);
        }
    }

    private void run() {
        System.out.println("Urban Wildlife Rescue Coordination System");
        List<MenuOption> menu = chooseMenu();
        if (menu.isEmpty()) {
            System.out.println("\nInput ended. Goodbye.");
            return;
        }

        while (true) {
            printMenu(menu);
            try {
                String choice = ask("Choice");
                if (!choice.equals("0") && menu.stream().noneMatch(option -> option.number().equals(choice))) {
                    System.out.println("Choose one of the options shown in your menu.");
                    continue;
                }

                switch (choice) {
                    case "1" -> reportIncident();
                    case "2" -> viewIncidents();
                    case "3" -> viewIncident();
                    case "4" -> registerTeam();
                    case "5" -> viewTeams();
                    case "6" -> changeDuty();
                    case "7" -> findAndAssign();
                    case "8" -> updateStatus();
                    case "9" -> searchAllPending();
                    case "10" -> System.out.println("Report saved to " + service.generateReport());
                    case "0" -> {
                        System.out.println("Goodbye.");
                        return;
                    }
                }
            } catch (NoSuchElementException e) {
                System.out.println("\nInput ended. Goodbye.");
                return;
            } catch (IllegalArgumentException e) {
                System.out.println("Cannot continue: " + e.getMessage());
            } catch (IOException e) {
                System.out.println("File operation failed: " + e.getMessage());
            } catch (ExecutionException e) {
                System.out.println("Team search failed: " + e.getCause().getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("Team search interrupted. Goodbye.");
                return;
            }

        }
    }

    private List<MenuOption> chooseMenu() {
        System.out.println("""
                Select your role
                1. Rescue team
                2. Rescue coordinator
                3. Reporter
                """);
        while (true) {
            System.out.print("Role: ");
            if (!input.hasNextLine()) {
                return List.of();
            }
            switch (input.nextLine().strip()) {
                case "1" -> {
                    return List.of(
                            new MenuOption("2", "List incidents by priority"),
                            new MenuOption("3", "View incident details"),
                            new MenuOption("8", "Update incident status"));
                }
                case "2" -> {
                    return List.of(
                            new MenuOption("4", "Register a rescue team"),
                            new MenuOption("5", "List rescue teams"),
                            new MenuOption("6", "Set team availability"),
                            new MenuOption("7", "Find and assign a team"),
                            new MenuOption("9", "Search teams for all pending incidents concurrently"),
                            new MenuOption("10", "Export completed and pending rescue report"));
                }
                case "3" -> {
                    return List.of(new MenuOption("1", "Report an incident"));
                }
                default -> System.out.println("Choose role 1, 2 or 3.");
            }
        }
    }

    private void printMenu(List<MenuOption> menu) {
        System.out.println();
        for (MenuOption option : menu) {
            System.out.println(option.number() + ". " + option.label());
        }
        System.out.println("0. Exit");
    }

    private void reportIncident() throws IOException {
        Incident.AnimalType animal = Inputs.option(ask("Animal (bird/reptile/mammal)"),
                Incident.AnimalType.class, "animal type");
        Incident.Condition condition = Inputs.option(ask("Condition (injured/trapped/displaced/abandoned)"),
                Incident.Condition.class, "animal condition");
        String location = Inputs.required(ask("Approximate location or district"), "Location");
        int count = Inputs.positiveInt(ask("Number of animals"), "Animal count");
        boolean danger = Inputs.yesNo(ask("Immediate danger (yes/no)"), "Immediate danger");
        Incident.Risk risk = Inputs.option(ask("Environmental risk (low/medium/high)"),
                Incident.Risk.class, "environmental risk");
        var skills = Inputs.keywords(ask("Required skills (semicolon-separated, blank for none)"), "Skill");
        var equipment = Inputs.keywords(ask("Required equipment (semicolon-separated, blank for none)"),
                "Equipment");
        String contact = Inputs.required(ask("Reporter phone or email"), "Reporter contact");
        Incident incident = new Incident(service.nextIncidentId(), animal, condition, location, count,
                danger, risk, skills, equipment, contact, Incident.Status.PENDING_ASSIGNMENT, "");
        service.addIncident(incident);
        System.out.printf("Saved incident %d | %s | %s%n",
                incident.id(), service.priority(incident), incident.status());
    }

    private void viewIncidents() {
        List<Incident> incidents = service.orderedIncidents();
        if (incidents.isEmpty()) {
            System.out.println("No incidents recorded.");
        }
        for (Incident incident : incidents) {
            printSummary(incident);
        }
    }

    private void viewIncident() {
        Incident incident = service.incident(incidentId());
        printSummary(incident);
        System.out.printf("Condition: %s | Animals: %d | Immediate danger: %s | Risk: %s%n",
                incident.condition(), incident.animalCount(), yesNo(incident.immediateDanger()), incident.risk());
        System.out.printf("Required skills: %s | Required equipment: %s%n",
                incident.skills(), incident.equipment());
        System.out.println("Reporter contact: " + incident.contact());
    }

    private void printSummary(Incident i) {
        System.out.printf("#%d | %s | %s | %s | %s | Team: %s%n", i.id(),
                i.animal(), i.location(), service.priority(i), i.status(), i.teamId().isEmpty() ? "-" : i.teamId());
    }

    private void registerTeam() throws IOException {
        String id = Inputs.required(ask("Team ID"), "Team ID");
        var members = Inputs.list(ask("Team members (semicolon-separated)"), "Member", false);
        var animals = RescueTeam.parseAnimals(ask("Animal categories (bird;reptile;mammal, select any)"));
        var skills = Inputs.keywords(ask("Rescue skills (semicolon-separated, blank for none)"), "Skill");
        var equipment = Inputs.keywords(ask("Available equipment (semicolon-separated, blank for none)"),
                "Equipment");
        String area = Inputs.required(ask("Team service area or district"), "Team service area");
        int capacity = Inputs.positiveInt(ask("Maximum simultaneous incidents"), "Team capacity");
        boolean onDuty = Inputs.yesNo(ask("Currently on duty (yes/no)"), "On duty");
        RescueTeam team = new RescueTeam(id, members, animals, skills, equipment, area, capacity, onDuty);
        service.addTeam(team);
        System.out.println("Saved team " + team.id() + ".");
    }

    private void viewTeams() {
        if (service.teams().isEmpty()) {
            System.out.println("No teams registered.");
        }
        for (RescueTeam team : service.teams()) {
            int active = service.workload(team.id());
            System.out.printf("%s | %s | %s | Workload %d/%d%n",
                    team.id(), team.status(active), team.area(), active, team.capacity());
            System.out.printf("  Members: %s | Categories: %s | Skills: %s | Equipment: %s%n",
                    team.members(), team.animals(), team.skills(), team.equipment());
        }
    }

    private void changeDuty() throws IOException {
        String id = ask("Team ID");
        boolean onDuty = Inputs.yesNo(ask("Set on duty (yes/no)"), "On duty");
        service.changeDuty(id, onDuty);
        System.out.println("Team availability saved.");
    }

    private void findAndAssign() throws IOException {
        boolean foundPending = false;
        System.out.println("Pending queue (highest priority first)");
        for (Incident i : service.orderedIncidents()) {
            if (i.status() == Incident.Status.PENDING_ASSIGNMENT) {
                printSummary(i);
                foundPending = true;
            }
        }
        if (!foundPending) {
            System.out.println("No pending incidents.");
            return;
        }
        int id = incidentId();
        List<RescueService.TeamMatch> matches = service.matchesFor(id);
        printMatches(matches);
        if (!matches.isEmpty()) {
            String team = ask("Team ID to assign (blank to cancel)");
            if (!team.isEmpty()) {
                service.assign(id, team);
                System.out.printf("Incident %d assigned to %s.%n", id, service.incident(id).teamId());
            }
        }
    }

    private void printMatches(List<RescueService.TeamMatch> matches) {
        if (matches.isEmpty()) {
            System.out.println("No suitable team has capacity. Incident stays Pending Assignment.");
        }
        for (RescueService.TeamMatch match : matches) {
            RescueTeam team = match.team();
            System.out.printf("  %s | %s | Workload %d/%d | Same area: %s%n",
                    team.id(), team.area(), match.workload(), team.capacity(), yesNo(match.local()));
        }
    }

    private void updateStatus() throws IOException {
        int id = incidentId();
        System.out.println("Current status: " + service.incident(id).status());
        Incident.Status status = switch (ask("New status (1 in progress, 2 completed, 3 return to pending)")) {
            case "1" -> Incident.Status.IN_PROGRESS;
            case "2" -> Incident.Status.COMPLETED;
            case "3" -> Incident.Status.PENDING_ASSIGNMENT;
            default -> throw new IllegalArgumentException("Choose status 1, 2 or 3.");
        };
        service.updateStatus(id, status);
        System.out.printf("Incident %d saved as %s.%n", id, status);
    }

    private void searchAllPending() throws InterruptedException, ExecutionException {
        List<RescueService.SearchResult> results = service.searchPendingConcurrently();
        if (results.isEmpty()) {
            System.out.println("No pending incidents.");
        }
        for (RescueService.SearchResult result : results) {
            System.out.printf("Incident %d | Worker: %s%n", result.incidentId(), result.worker());
            printMatches(result.teams());
        }
    }

    private int incidentId() {
        return Inputs.positiveInt(ask("Incident ID"), "Incident ID");
    }

    private String ask(String label) {
        System.out.print(label + ": ");
        return input.nextLine().strip();
    }

    private static String yesNo(boolean value) {
        return value ? "yes" : "no";
    }
}