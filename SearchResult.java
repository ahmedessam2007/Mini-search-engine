public class SearchResult implements Comparable<SearchResult> {
    public int docId;
    public String title;
    public int score;

    public SearchResult(int docId, String title, int score) {
        this.docId = docId;
        this.title = title;
        this.score = score;
    }

    @Override
    public int compareTo(SearchResult other) {
        return Integer.compare(this.score, other.score);
    }

    @Override
    public String toString() {
        return "[Doc #" + docId + "] " + title + " (Score: " + score + ")";
    }
}
