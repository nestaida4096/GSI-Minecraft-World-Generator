package jp.nestaida.gsiworld;

/**
 * Non-JavaFX entry point for classpath-based Gradle application distributions.
 * Keeping the main class separate avoids the Java launcher treating it as a
 * JavaFX Application subclass and rejecting the classpath launch.
 */
public final class App {
    private App() {}

    public static void main(String[] args) {
        javafx.application.Application.launch(WorkspaceApplication.class, args);
    }
}
