import java.util.*;
import java.io.*;

public class NebulaCache implements Serializable {
    private static final long serialVersionUID = 2L;
    private static final int CAPACITY = 5; // Cache can hold a maximum of 5 entries

    private HashMap<String, String> cacheMap = new HashMap<>();

    // --- LRU TRACKING ---
    // accessOrder = true means: every get()/put() moves the key to the END
    // of iteration order. So the FRONT of iteration order is always the
    // Least-Recently-Used key -> that's what we evict.
    private LinkedHashMap<String, Boolean> lruTracker = new LinkedHashMap<>(16, 0.75f, true);

    // --- FIFO TRACKING ---
    // Plain queue of insertion order. Unlike LRU, this is NEVER reordered on
    // access/hit - only insertion order matters, so the oldest inserted key
    // is always the one evicted, regardless of how often it's been searched.
    private Queue<String> fifoQueue = new LinkedList<>();

    // --- LFU TRACKING ---
    private HashMap<String, Integer> frequencyCounts = new HashMap<>();
    // Tracks insertion order purely to break ties in LFU eviction: if two
    // keys have the same lowest frequency, the one inserted first is evicted.
    private LinkedList<String> insertionOrder = new LinkedList<>();

    // Set by addToCache()/evictData() during the most recent call; null if no eviction happened
    private transient String lastEvictedKey = null;

    // --- SEARCH LOGIC ---
    public String searchCache(String key) {
        if (cacheMap.containsKey(key)) {
            // Touch LRU tracker: this call alone reorders it to "most recently used"
            // because lruTracker was built with accessOrder = true.
            lruTracker.get(key);

            // Bump LFU frequency on every hit
            frequencyCounts.merge(key, 1, Integer::sum);

            return cacheMap.get(key);
        }
        return null; // Cache Miss
    }

    // --- ADD TO CACHE LOGIC ---
    public void addToCache(String key, String value, String policy) {
        lastEvictedKey = null;

        if (cacheMap.size() >= CAPACITY && !cacheMap.containsKey(key)) {
            lastEvictedKey = evictData(policy);
        }

        cacheMap.put(key, value);
        lruTracker.put(key, Boolean.TRUE); // inserting also counts as "just used"
        if (!fifoQueue.contains(key)) fifoQueue.add(key);
        frequencyCounts.put(key, frequencyCounts.getOrDefault(key, 0) + 1);
        if (!insertionOrder.contains(key)) insertionOrder.add(key);
    }

    // --- EVICTION LOGIC (policy actually determines which key is picked) ---
    private String evictData(String policy) {
        String keyToRemove;

        switch (policy) {
            case "FIFO":
                // Remove the very first item that ever entered the cache
                keyToRemove = fifoQueue.poll();
                break;

            case "LFU":
                // Find the least-frequently-used key; ties broken by oldest insertion
                keyToRemove = insertionOrder.isEmpty() ? null : insertionOrder.get(0);
                int minFreq = Integer.MAX_VALUE;
                for (String k : insertionOrder) {
                    int f = frequencyCounts.getOrDefault(k, 0);
                    if (f < minFreq) {
                        minFreq = f;
                        keyToRemove = k;
                    }
                }
                break;

            case "LRU":
            default:
                // Front of the accessOrder LinkedHashMap = least recently used
                keyToRemove = lruTracker.keySet().iterator().next();
                break;
        }

        // Clean the evicted key out of every tracking structure
        cacheMap.remove(keyToRemove);
        lruTracker.remove(keyToRemove);
        fifoQueue.remove(keyToRemove);
        frequencyCounts.remove(keyToRemove);
        insertionOrder.remove(keyToRemove);

        System.out.println("SYSTEM LOG: Evicted [" + keyToRemove + "] using policy: " + policy);
        return keyToRemove;
    }

    public String getLastEvictedKey() {
        return lastEvictedKey;
    }

    // --- LIVE CACHE VISUALIZATION ---
    // Returns the current cache keys ordered the way that matters for the
    // given policy, so the UI can show, e.g., "most-recent-first" for LRU.
    public List<String> getOrderedKeys(String policy) {
        List<String> ordered = new ArrayList<>();

        switch (policy) {
            case "FIFO":
                ordered.addAll(fifoQueue); // oldest -> newest, insertion order
                break;

            case "LFU":
                ordered.addAll(insertionOrder);
                // Sort highest frequency first; stable sort keeps insertion order for ties
                ordered.sort((a, b) -> frequencyCounts.getOrDefault(b, 0) - frequencyCounts.getOrDefault(a, 0));
                break;

            case "LRU":
            default:
                ordered.addAll(lruTracker.keySet()); // least-recent -> most-recent
                Collections.reverse(ordered); // flip so most-recent-first, as requested
                break;
        }
        return ordered;
    }

    // --- RESET (clears cache + all tracking structures) ---
    public void reset() {
        cacheMap.clear();
        lruTracker.clear();
        fifoQueue.clear();
        frequencyCounts.clear();
        insertionOrder.clear();
        lastEvictedKey = null;
    }

    // --- POLICY COMPARISON SIMULATOR ---
    // Replays a sequence of previously-searched keys against ONE policy at a
    // time, using entirely local/throwaway structures so the live cache is
    // never touched. Returns {hits, misses}.
    public static int[] simulatePolicy(List<String> keySequence, String policy, int capacity) {
        HashMap<String, Boolean> present = new HashMap<>();
        LinkedHashMap<String, Boolean> lru = new LinkedHashMap<>(16, 0.75f, true);
        Queue<String> fifo = new LinkedList<>();
        HashMap<String, Integer> freq = new HashMap<>();
        LinkedList<String> order = new LinkedList<>();

        int hits = 0, misses = 0;

        for (String key : keySequence) {
            if (present.containsKey(key)) {
                hits++;
                lru.get(key); // reorder for LRU
                freq.merge(key, 1, Integer::sum);
            } else {
                misses++;
                if (present.size() >= capacity) {
                    String evict;
                    switch (policy) {
                        case "FIFO":
                            evict = fifo.poll();
                            break;
                        case "LFU":
                            evict = order.isEmpty() ? null : order.get(0);
                            int minF = Integer.MAX_VALUE;
                            for (String k : order) {
                                int f = freq.getOrDefault(k, 0);
                                if (f < minF) { minF = f; evict = k; }
                            }
                            break;
                        case "LRU":
                        default:
                            evict = lru.keySet().iterator().next();
                            break;
                    }
                    present.remove(evict);
                    lru.remove(evict);
                    fifo.remove(evict);
                    freq.remove(evict);
                    order.remove(evict);
                }
                present.put(key, true);
                lru.put(key, true);
                fifo.add(key);
                freq.put(key, freq.getOrDefault(key, 0) + 1);
                order.add(key);
            }
        }
        return new int[]{hits, misses};
    }

    // --- SERIALIZATION (Saving and Loading Cache State) ---
    public void saveCacheToDisk() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream("cache_state.ser"))) {
            oos.writeObject(this.cacheMap);
            oos.writeObject(this.fifoQueue);
            oos.writeObject(this.lruTracker);
            oos.writeObject(this.frequencyCounts);
            oos.writeObject(this.insertionOrder);
            System.out.println("Cache State Successfully Saved to Disk.");
        } catch (IOException e) { e.printStackTrace(); }
    }

    @SuppressWarnings("unchecked")
    public void loadCacheFromDisk() {
        File file = new File("cache_state.ser");
        if (!file.exists()) return; // Do nothing if no save file exists
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            cacheMap = (HashMap<String, String>) ois.readObject();
            fifoQueue = (LinkedList<String>) ois.readObject();
            lruTracker = (LinkedHashMap<String, Boolean>) ois.readObject();
            frequencyCounts = (HashMap<String, Integer>) ois.readObject();
            insertionOrder = (LinkedList<String>) ois.readObject();
            System.out.println("Previous Cache Session Restored.");
        } catch (Exception e) {
            // Old save files from the previous version of this class won't match
            // this structure, so we just start fresh instead of crashing.
            System.out.println("Initialization: Starting with a fresh cache.");
        }
    }

    public String getCurrentCacheContent() {
        return cacheMap.keySet().toString();
    }

    public int getCapacity() {
        return CAPACITY;
    }
}