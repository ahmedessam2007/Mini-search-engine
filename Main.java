import java.awt.Desktop;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Paths;

public class Main {
    public static void main(String[] args) throws Exception {
        int port = 8080;

        DocumentManager docManager = new DocumentManager();
        SearchEngine searchEngine = new SearchEngine(docManager);

        // Load the user's documents.txt corpus if present
        if (Files.exists(Paths.get("documents.txt"))) {
            docManager.loadFromFile("documents.txt");
        } else {
            System.out.println("Notice: documents.txt not found; starting with an empty corpus.");
        }

        searchEngine.buildFullIndex();

        SearchWebServer server = new SearchWebServer(docManager, searchEngine);
        server.start(port);

        String url = "http://localhost:" + port;
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            } else {
                System.out.println("Open in your browser: " + url);
            }
        } catch (Exception e) {
            System.out.println("Open in your browser: " + url);
        }
    }
}
