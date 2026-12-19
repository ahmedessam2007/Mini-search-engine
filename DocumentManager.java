import java.io.*;
import java.util.*;

public class DocumentManager {

    private HashMap<Integer, Document> documents = new HashMap<>();

    private HashSet<String> stopWords = new HashSet<>(
        Arrays.asList("the", "a", "an", "is", "are", "was", "were",
         "in", "on", "at", "to", "from", "by", "and", "or", "but", "of"));

    private int nextId = 1;

    public void loadFromFile(String filePath) {
        documents.clear();
        nextId = 1;

        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split("\\|", 3);
                if (parts.length == 3) {
                    int id = Integer.parseInt(parts[0].trim());
                    String title = parts[1];
                    String content = parts[2];

                    Document doc = new Document(id, title, content);
                    documents.put(id, doc);
                    nextId = Math.max(nextId, id + 1);
                } else {
                    System.err.println("Invalid line format: " + line);
                }
            }
            System.out.println("Documents loaded successfully!");
        } catch (IOException | NumberFormatException e) {
            System.err.println("Error loading documents: " + e.getMessage());
        }
    }

    public void saveToFile(String filePath) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath))) {
            for (Document doc : documents.values()) {
                String safeTitle = doc.getTitle() == null ? "" : doc.getTitle().replaceAll("[\\r\\n|]+", " ").trim();
                String safeContent = doc.getContent() == null ? "" : doc.getContent().replaceAll("[\\r\\n|]+", " ").trim();
                writer.write(doc.getId() + "|" + safeTitle + "|" + safeContent);
                writer.newLine();
            }
            System.out.println("Documents saved successfully!");
        } catch (IOException e) {
            System.err.println("Error saving documents: " + e.getMessage());
        }
    }

    public Document addDocument(String title, String content) {
        Document doc = new Document(nextId++, title, content);
        documents.put(doc.getId(), doc);
        return doc;
    }

    public void restoreDocument(Document doc) {
        if (doc != null) {
            documents.put(doc.getId(), doc);
            nextId = Math.max(nextId, doc.getId() + 1);
        }
    }

    public Document deleteDocument(int id) {
        return documents.remove(id);
    }

    public Document getDocument(int id) {
        return documents.get(id);
    }

    public Collection<Document> getAllDocuments() {
        return documents.values();
    }

    public List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) {
            return tokens;
        }
        // Normalize to lowercase and strip punctuation so "java." matches "java"
        text = text.toLowerCase().replaceAll("[^a-z0-9\\s]", " ").trim();
        if (text.isEmpty()) {
            return tokens;
        }
        String[] words = text.split("\\s+");
        for (String word : words) {
            if (!word.isEmpty() && !stopWords.contains(word)) {
                tokens.add(word);
            }
        }
        return tokens;
    }

    public int getDocumentsCount() {
        return documents.size();
    }

    public boolean documentExists(int id) {
        return documents.containsKey(id);
    }
}
