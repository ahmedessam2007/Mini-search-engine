import java.util.*;

public class SearchEngine {
    private HashMap<String, LinkedList<Posting>> invertedIndex = new HashMap<>();
    private DocumentManager docManager;
    private Trie trie = new Trie();

    public SearchEngine(DocumentManager docManager) {
        this.docManager = docManager;
    }

    public void buildFullIndex() {
        invertedIndex.clear();
        trie = new Trie();
        for (Document doc : docManager.getAllDocuments()) {
            indexDocument(doc);
        }
    }

    public void indexDocument(Document doc) {
        if (doc == null) return;

        String content = (doc.content != null) ? doc.content : "";
        String title = (doc.title != null) ? doc.title : "";

        String str = title + " " + content;

        List<String> list = docManager.tokenize(str);
        if (list == null || list.isEmpty()) return;

        HashMap<String, Integer> counts = new HashMap<>();

        for (String word : list) {
            counts.put(word, counts.getOrDefault(word, 0) + 1);
            trie.insert(word);
        }

        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            String key = entry.getKey();
            int value = entry.getValue();

            Posting posting = new Posting(doc.id, value);

            if (!invertedIndex.containsKey(key)) {
                invertedIndex.put(key, new LinkedList<>());
            }
            invertedIndex.get(key).add(posting);
        }
    }

    public void removeDocument(int docId) {
        Iterator<Map.Entry<String, LinkedList<Posting>>> it = invertedIndex.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, LinkedList<Posting>> entry = it.next();
            Iterator<Posting> linkedlistIterator = entry.getValue().iterator();
            while (linkedlistIterator.hasNext()) {
                if (linkedlistIterator.next().docId == docId) {
                    linkedlistIterator.remove();
                }
            }
            if (entry.getValue().isEmpty()) {
                it.remove();
            }
        }
    }

    public List<String> suggest(String prefix) {
        if (prefix == null || prefix.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<String> raw = trie.suggest(prefix.toLowerCase().trim());
        List<String> activeSuggestions = new ArrayList<>();
        for (String word : raw) {
            if (invertedIndex.containsKey(word)) {
                activeSuggestions.add(word);
            }
        }
        return activeSuggestions;
    }

    public List<SearchResult> searchTop5(String query) {
        if (query == null) return Collections.emptyList();

        List<String> list = docManager.tokenize(query);
        if (list == null || list.isEmpty()) return Collections.emptyList();

        Set<String> unique = new HashSet<>(list);
        HashMap<Integer, Integer> docScores = new HashMap<>();

        for (String word : unique) {
            LinkedList<Posting> postings = invertedIndex.get(word);
            if (postings == null) continue;

            for (Posting posting : postings) {
                int id = posting.docId;
                int freq = posting.frequency;
                docScores.put(id, docScores.getOrDefault(id, 0) + freq);
            }
        }

        if (docScores.isEmpty()) return Collections.emptyList();

        PriorityQueue<SearchResult> minHeap = new PriorityQueue<>((a, b) -> Integer.compare(a.score, b.score));

        for (Map.Entry<Integer, Integer> entry : docScores.entrySet()) {
            Document doc = docManager.getDocument(entry.getKey());
            if (doc == null) continue;

            minHeap.offer(new SearchResult(entry.getKey(), doc.title, entry.getValue()));

            if (minHeap.size() > 5) {
                minHeap.poll();
            }
        }

        List<SearchResult> results = new ArrayList<>();

        while (!minHeap.isEmpty()) {
            results.add(minHeap.poll());
        }

        Collections.reverse(results);

        return results;
    }
}
