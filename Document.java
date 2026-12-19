public class Document {
    public int id;
    public String title;
    public String content;

    public Document(int id, String title, String content) {
        this.id = id;
        this.title = title;
        this.content = content;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    @Override
    public String toString() {
        return "[ID: " + id + "] " + title + "\n   " + content;
    }
}
