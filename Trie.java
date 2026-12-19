import java.util.*;

public class Trie {

    private static class TrieNode {
        HashMap<Character, TrieNode> children = new HashMap<>();
        boolean isWord = false; 
    }

    private TrieNode root = new TrieNode();

    
    public void insert(String word) {
        if (word == null || word.isEmpty()) return;
        TrieNode current = root;
        for (char c : word.toCharArray()) {
            if (!current.children.containsKey(c)) {
                current.children.put(c, new TrieNode()); 
            }
            current = current.children.get(c); 
        }
        current.isWord = true; 
    }

    public List<String> suggest(String prefix) {
        List<String> results = new ArrayList<>();
        if (prefix == null || prefix.isEmpty()) return results;

        TrieNode current = root;
        for (char c : prefix.toCharArray()) {
            if (!current.children.containsKey(c)) {  
                return results;
            }
            current = current.children.get(c);
        }
        collect(current, new StringBuilder(prefix), results);
        return results;
    }

    private void collect(TrieNode node, StringBuilder path, List<String> results) {
        if (node.isWord) { 
            results.add(path.toString());
        }
        for (char c : node.children.keySet()) {
            path.append(c);
            collect(node.children.get(c), path, results);
            path.deleteCharAt(path.length() - 1); 
        }
    }
}
