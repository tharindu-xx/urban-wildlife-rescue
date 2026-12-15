import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.NoSuchElementException;
import java.util.Scanner;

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
            }
        }
    }

    private void printMenu() {
        System.out.println("""

                0. Exit
                """);
    }

    private String ask(String label) {
        System.out.print(label + ": ");
        return input.nextLine().strip();
    }
}