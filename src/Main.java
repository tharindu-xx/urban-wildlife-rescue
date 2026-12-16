import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.List;

public final class Main {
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
        while (true) {
            printMenu();
            try {
                switch (ask("Choice")) {
                    case "1" -> reportIncident();
                    case "2" -> viewIncidents();
                    case "3" -> viewIncident();
                    case "0" -> {
                        System.out.println("Goodbye.");
                        return;
                    }
                    default -> System.out.println("Choose a menu number from 0 to 10.");
                }
            } catch (NoSuchElementException e) {
                System.out.println("\nInput ended. Goodbye.");
                return;
            } catch (IllegalArgumentException e) {
                System.out.println("Cannot continue: " + e.getMessage());
            } catch (IllegalArgumentException e) {
            System.out.println("Cannot continue: " + e.getMessage());
            } catch (IOException e) {
            System.out.println("File operation failed: " + e.getMessage());
        }

        }
    }

    private void printMenu() {
        System.out.println("""
                
                1. Report an incident
                2. List incidents by priority
                3. View incident details                
                0. Exit
                """);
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