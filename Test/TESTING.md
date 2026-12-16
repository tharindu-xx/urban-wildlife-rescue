# Run the wildlife rescue tests

Use Java 17 or newer. Extract the ZIP and copy `pom.xml` and the `test` folder into your project root, alongside your existing `src` folder. Keep each test class in the default package so it can access the application's package-private classes.

## IntelliJ IDEA

1. Open your project and right-click `pom.xml`. Choose **Add as Maven Project** if the project has yet to be imported.
2. Open the **Maven** tool window and run **Lifecycle → test**. Check the results in the run output. You can also run an individual test class with the green icon beside its class declaration.

With Maven on your PATH, you can run `mvn test` from the project root. Maven puts test reports in `target/surefire-reports/`.

| Test class | Coverage |
|---|---|
| `InputsAndModelsTest` | Text, numbers, yes/no, choices, list validation, incident state, and rescue-team IDs and duty status |
| `PriorityCalculatorTest` | Condition weights, category boundaries, risk and danger contributions, and the animal-count cap |
| `CsvStoreTest` | Incident and team CSV reads and writes, quoting, invalid rows, and report columns |
| `RescueServiceTest` | IDs, startup validation, priority order, matching, assignments, workload, status, worker searches, and failed saves |
| `MainTest` | Role menus, restricted options, retries in both forms, and end-of-input behavior |

The tests create their own records in temporary directories. If you commit the test suite, include `pom.xml`, `test/` and this guide. Keep the generated `target/` directory out of Git.
