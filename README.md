# Project-BLACKOUT

BLACKOUT is a Java 21 and JavaFX teaching simulator for network connectivity and capacity. It does not provide operational advice.

## Build and launch

Use JDK 21 and Maven 3.9.16 or later. Set JAVA_HOME to the JDK directory. From the repository root run

```sh
mvn clean verify
mvn javafx:run
```

[Design decisions](docs/decisions.md) · [Phase checkpoints](docs/checkpoints.md)

The GitHub Actions workflow runs verification for pushes and pull requests. The coverage report is generated at `target/site/jacoco/index.html`.
