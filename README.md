# Nebula Intelligent Cache System

A Java-based cache simulator implementing LRU, FIFO, and LFU replacement policies with a Swing GUI — built as a Data Structures & Algorithms (DSA) project in my 3rd semester at HITMS. This is my first project on GitHub!

## About the Project

Nebula Cache simulates how modern systems (like databases, browsers, and CDNs) manage limited memory by deciding which data to keep and which to evict. Every time a "search key" is requested, the system checks whether it's already in the cache (a **hit**) or needs to be fetched from the database (a **miss**), and tracks efficiency in real time.

## Features

- **Multiple Replacement Policies**: LRU (Least Recently Used), FIFO (First In First Out), and LFU (Least Frequently Used)
- **Live Cache Visualization**: See the cache contents update in real time, ordered most-recent-first
- **Hit/Miss Analytics**: Real-time tracking of hits, misses, and cache efficiency percentage
- **Policy Comparison**: Compare how different strategies perform on the same data
- **Simulated DB Fetch Delay**: Mimics real database latency (in ms) to show why caching matters
- **Swing GUI**: Simple, clean desktop interface built with Java Swing
- **Data Serialization**: Cache state can be saved and restored

## Tech Stack

- **Language**: Java
- **GUI**: Java Swing
- **Concepts Used**: Hash Maps, Doubly Linked Lists, Queues, Serialization

## How It Works (Real-Life Analogy)

Think of the cache like your phone's recently used apps. If you open an app you used a moment ago, it opens instantly (cache hit). If you open something new, your phone has to load it fresh (cache miss/database fetch). When memory runs out, the phone decides what to close — that's exactly what LRU/FIFO/LFU policies do here.

## Screenshots

**Initial State:**
![Initial Cache State](screenshots/screenshot1.png)

**Cache in Action (Hits/Misses tracking):**
![Cache Search Results](screenshots/screenshot2.png)

## How to Run

1. Clone the repository
   ```bash
   git clone https://github.com/your-username/nebula-intelligent-cache-system.git
   ```
2. Open the project in your Java IDE (IntelliJ / Eclipse / VS Code)
3. Run the main class to launch the Swing GUI
4. Enter a search key and click **Search** to see cache hits/misses in action
5. Use **Compare Policies** to test different strategies, or **Reset** to start fresh

## Author

Built by Aima as part of the DSA course (3rd Semester) at Hyderabad Institute of Technology and Management Sciences (HITMS).
This is my first project uploaded on GitHub! 🚀

## License

This project is open for educational use.
