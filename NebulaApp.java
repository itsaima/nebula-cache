import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.ArrayList;

public class NebulaApp extends JFrame {
    private NebulaCache smartCache = new NebulaCache();
    private NebulaDatabase cloudDB = new NebulaDatabase();

    // UI Components for User Interaction
    private JComboBox<String> policySelector = new JComboBox<>(new String[]{"LRU", "FIFO", "LFU"});
    private JTextField searchField = new JTextField(12);
    private JTextPane logArea = new JTextPane(); // was JTextArea - upgraded for color-coded text
    private JLabel analystLabel = new JLabel("Hits: 0 | Misses: 0 | Efficiency: 0.0%");
    private JLabel cacheViewLabel = new JLabel(" "); // live cache visualization

    // Analytics Variables for Performance Monitoring
    private int totalSearches = 0;
    private int cacheHits = 0;

    // Records every searched key in order, so "Compare Policies" can replay
    // the same sequence against LRU / FIFO / LFU. Capped at 30 most recent.
    private List<String> keyHistory = new ArrayList<>();
    private static final int HISTORY_LIMIT = 30;
    private static final int COMPARE_N = 15; // how many recent keys to compare with

    // Text styles for the color-coded log (StyledDocument attributes)
    private SimpleAttributeSet hitStyle = new SimpleAttributeSet();
    private SimpleAttributeSet missStyle = new SimpleAttributeSet();
    private SimpleAttributeSet evictStyle = new SimpleAttributeSet();
    private SimpleAttributeSet plainStyle = new SimpleAttributeSet();

    public NebulaApp() {
        // Load any previously saved cache data at startup
        smartCache.loadCacheFromDisk();

        // Window Configuration
        setTitle("Nebula Cache: System Architecture Pro");
        setLayout(new FlowLayout());
        getContentPane().setBackground(new Color(245, 245, 245));

        // Set up the color styles used in the log
        StyleConstants.setForeground(hitStyle, new Color(0, 140, 0));      // green
        StyleConstants.setBold(hitStyle, true);
        StyleConstants.setForeground(missStyle, new Color(200, 0, 0));    // red
        StyleConstants.setBold(missStyle, true);
        StyleConstants.setForeground(evictStyle, new Color(230, 140, 0)); // orange
        StyleConstants.setBold(evictStyle, true);
        StyleConstants.setForeground(plainStyle, Color.DARK_GRAY);

        // Adding UI elements to the frame
        add(new JLabel("Strategy:"));
        add(policySelector);
        add(new JLabel("Search Key:"));
        add(searchField);
        JButton searchBtn = new JButton("Search");
        add(searchBtn);

        JButton compareBtn = new JButton("Compare Policies");
        add(compareBtn);

        JButton resetBtn = new JButton("Reset");
        add(resetBtn);

        // Setup Analytics Display
        analystLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        analystLabel.setForeground(new Color(0, 102, 204));
        add(analystLabel);

        // Live cache visualization panel
        cacheViewLabel.setFont(new Font("Monospaced", Font.PLAIN, 12));
        cacheViewLabel.setForeground(new Color(90, 40, 140));
        cacheViewLabel.setPreferredSize(new Dimension(460, 20));
        add(cacheViewLabel);

        logArea.setEditable(false);
        logArea.setPreferredSize(new Dimension(430, 260));
        add(new JScrollPane(logArea));

        // Re-draw the live cache view whenever the dropdown selection changes,
        // since the "order that matters" is different per policy
        policySelector.addActionListener(e -> updateCacheView());

        // Define button behaviors
        searchBtn.addActionListener(e -> runSearchProcess());
        compareBtn.addActionListener(e -> runPolicyComparison());
        resetBtn.addActionListener(e -> resetEverything());

        // Save the cache data when the user closes the application
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                smartCache.saveCacheToDisk();
                System.exit(0);
            }
        });

        updateCacheView(); // draw initial (likely empty, or restored) cache state

        setSize(520, 620);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE); // Handle close via listener
        setLocationRelativeTo(null); // Center window on screen
        setVisible(true);
    }

    private void runSearchProcess() {
        String key = searchField.getText().trim();
        String selectedPolicy = (String) policySelector.getSelectedItem();
        if (key.isEmpty()) return;

        totalSearches++;
        long startTime = System.currentTimeMillis();

        // Track this key for later Policy Comparison replay
        keyHistory.add(key);
        if (keyHistory.size() > HISTORY_LIMIT) keyHistory.remove(0);

        // 1. Check the Fast Cache first
        String result = smartCache.searchCache(key);

        if (result != null) {
            // Scenario: Data found in Cache (Hit)
            cacheHits++;
            long timeTaken = System.currentTimeMillis() - startTime;
            updateLog("HIT", key, result, timeTaken, null);
        } else {
            // Scenario: Data not in Cache, fetch from Slow Storage (Miss)
            result = cloudDB.fetchFromCloud(key);
            long timeTaken = System.currentTimeMillis() - startTime;
            if (result != null) {
                smartCache.addToCache(key, result, selectedPolicy);
                String evicted = smartCache.getLastEvictedKey(); // null if nothing was evicted
                updateLog("MISS", key, result, timeTaken, evicted);
            } else {
                appendColored("NOT FOUND: " + key + "\n---\n", missStyle);
            }
        }
        updateAnalytics();
        updateCacheView();
    }

    // Calculate and display Hit-Rate efficiency
    private void updateAnalytics() {
        double hitRate = (cacheHits * 100.0) / totalSearches;
        int misses = totalSearches - cacheHits;
        analystLabel.setText(String.format("Hits: %d | Misses: %d | Efficiency: %.1f%%",
                            cacheHits, misses, hitRate));
    }

    // Redraws the live cache visualization panel using policy-specific ordering
    private void updateCacheView() {
        String policy = (String) policySelector.getSelectedItem();
        List<String> ordered = smartCache.getOrderedKeys(policy);
        String orderLabel = policy.equals("LRU") ? "most-recent-first"
                           : policy.equals("FIFO") ? "insertion order"
                           : "frequency order";
        cacheViewLabel.setText("Cache (" + orderLabel + "): " + ordered);
    }

    // Writes one log entry, color-coded: green for HIT, red for MISS, orange for eviction
    private void updateLog(String type, String key, String val, long time, String evictedKey) {
        SimpleAttributeSet style = type.equals("HIT") ? hitStyle : missStyle;
        String icon = type.equals("HIT") ? "\u2714 CACHE HIT" : "\u2601 DB FETCH (MISS)";

        appendColored(icon + " | Key: " + key + " | Time: " + time + "ms\n", style);
        appendColored("Data: " + val + "\n", plainStyle);

        if (evictedKey != null) {
            String policy = (String) policySelector.getSelectedItem();
            appendColored("EVICTED: " + evictedKey + " (" + policy + ")\n", evictStyle);
        }

        appendColored("Active Cache Keys: " + smartCache.getCurrentCacheContent() + "\n---\n", plainStyle);
    }

    // Helper to append colored text into the JTextPane's StyledDocument
    private void appendColored(String text, AttributeSet style) {
        StyledDocument doc = logArea.getStyledDocument();
        try {
            doc.insertString(doc.getLength(), text, style);
        } catch (BadLocationException e) {
            e.printStackTrace();
        }
        logArea.setCaretPosition(doc.getLength()); // auto-scroll to bottom
    }

    // --- POLICY COMPARISON MODE ---
    // Replays the last COMPARE_N searched keys through all three policies
    // and shows hit/miss counts side by side.
    private void runPolicyComparison() {
        if (keyHistory.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Search a few keys first, then Compare Policies will replay them.",
                "No Search History Yet", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        int fromIndex = Math.max(0, keyHistory.size() - COMPARE_N);
        List<String> sequence = keyHistory.subList(fromIndex, keyHistory.size());
        int capacity = smartCache.getCapacity();

        int[] lruResult = NebulaCache.simulatePolicy(sequence, "LRU", capacity);
        int[] fifoResult = NebulaCache.simulatePolicy(sequence, "FIFO", capacity);
        int[] lfuResult = NebulaCache.simulatePolicy(sequence, "LFU", capacity);

        String message = String.format(
            "Replayed last %d searched keys: %s\n\n" +
            "%-8s %-8s %-8s%n" +
            "%-8s %-8d %-8d%n" +
            "%-8s %-8d %-8d%n" +
            "%-8s %-8d %-8d%n",
            sequence.size(), sequence,
            "Policy", "Hits", "Misses",
            "LRU", lruResult[0], lruResult[1],
            "FIFO", fifoResult[0], fifoResult[1],
            "LFU", lfuResult[0], lfuResult[1]
        );

        JTextArea resultArea = new JTextArea(message);
        resultArea.setEditable(false);
        resultArea.setFont(new Font("Monospaced", Font.PLAIN, 13));
        JOptionPane.showMessageDialog(this, resultArea, "Policy Comparison", JOptionPane.PLAIN_MESSAGE);
    }

    // --- RESET ---
    // Clears the cache and resets all analytics back to zero.
    private void resetEverything() {
        smartCache.reset();
        totalSearches = 0;
        cacheHits = 0;
        keyHistory.clear();

        analystLabel.setText("Hits: 0 | Misses: 0 | Efficiency: 0.0%");
        logArea.setText("");
        updateCacheView();

        appendColored("Cache and analytics have been reset.\n---\n", plainStyle);
    }

    public static void main(String[] args) { new NebulaApp(); }
}