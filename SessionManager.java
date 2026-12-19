import java.util.*;

public class SessionManager {
    private static class Action {
        String type; 
        Document doc;

        Action(String type, Document doc) {
            this.type = type;
            this.doc = doc;
        }
    }

    private Queue<String> queryQueue = new LinkedList<>();
    private Stack<String> backStack = new Stack<>();
    private Stack<String> forwardStack = new Stack<>();
    private Stack<Action> undoStack = new Stack<>();
    private String currentQuery = null;

    
    public void enqueueQuery(String s) {
        queryQueue.add(s);
    }

    
    public boolean hasPendingQueries() {
        return !queryQueue.isEmpty();
    }

   
    public String processNextQuery() {
        String next = queryQueue.poll(); 
        if (next == null) return null;
        if (currentQuery != null) backStack.push(currentQuery);
        forwardStack.clear(); 
        currentQuery = next;
        return currentQuery;
    }

    
    public String goBack() {
        if (backStack.isEmpty()) return null;
        if (currentQuery != null) forwardStack.push(currentQuery);
        currentQuery = backStack.pop();
        return currentQuery;
    }

  
    public String goForward() {
        if (forwardStack.isEmpty()) return null;
        if (currentQuery != null) backStack.push(currentQuery);
        currentQuery = forwardStack.pop();
        return currentQuery;
    }

    public String getCurrentQuery() {
        return currentQuery;
    }

    
    public void recordAdd(Document doc) {
        undoStack.push(new Action("ADD", doc));
    }

    
    public void recordDelete(Document doc) {
        undoStack.push(new Action("DELETE", doc));
    }

    
    public String undo(DocumentManager docManager, SearchEngine engine) {
        if (undoStack.isEmpty()) return "nothing to undo"; 

        Action last = undoStack.pop();

        if (last.type.equals("ADD")) { 
            docManager.deleteDocument(last.doc.id);
            engine.removeDocument(last.doc.id);
            return "last is removed: #" + last.doc.id;
        } else { 
            docManager.restoreDocument(last.doc);
            engine.indexDocument(last.doc);
            return "last is restored: #" + last.doc.id;
        }
    }
}
