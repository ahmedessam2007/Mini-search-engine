# Plato — Local Document Search Engine

Plato is a simple local document search engine built in **pure Java** with no external libraries. Instead of relying on third-party search frameworks, it implements core data structures from scratch—including an inverted index, a Trie for autocomplete, a min-heap for ranking, and queues and stacks for search history and undo operations.

It runs a lightweight built-in HTTP server connected to a clean, minimal web interface, allowing you to search, read, and manage documents right from your browser. All documents are saved locally in a plain text file (`documents.txt`), making the project easy to run and a practical example of how search engines work under the hood.

## Screenshots

![Plato Search Home](screenshots/home.png)

![Plato Search Results](screenshots/search-results.png)

## Features

* **Fast Search:** Tokenizes text, removes stop words, and returns the Top-5 most relevant documents.

* **Autocomplete:** Suggests words as you type using a Trie.

* **Highlighting & Reader:** Highlights matched words in results and opens full documents side-by-side.

* **History & Queue:** Supports `Back` / `Forward` search history and a `Queue` for pending queries.

* **Document Management:** Add, edit, delete, or upload `.txt` files with an `Undo` button.

* **Local Storage:** Saves and loads documents from `documents.txt`.

## Data Structures Used

* **HashMap (Inverted Index):** Maps words to the documents containing them.

* **Trie:** Powers real-time prefix autocomplete.

* **PriorityQueue (Min-Heap):** Finds the Top-5 scoring results.

* **Queue & Stacks:** Handles query queuing, Back/Forward history, and Undo actions.

## How to Run

Make sure you have **JDK 11 or later** installed, then open a terminal inside the project folder (where `Main.java` is located):

```
javac -d out *.java
java -cp out Main

```

Then open **`http://localhost:8080`** in your browser. Press `Ctrl + C` to stop the server.
