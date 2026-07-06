import java.io.*;
import java.util.*;

public class NebulaDatabase {
    private String fileName = "nebula_cloud_storage.txt";

    public NebulaDatabase() {
        // Create a sample database file if it does not already exist
        File file = new File(fileName);
        if (!file.exists()) {
            try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
                writer.println("Java:A high-level object-oriented language.");
                writer.println("Hashing:Converting data into a unique fixed-size value.");
                writer.println("Cloud:Remote storage accessible via the internet.");
                writer.println("Latency:The delay before a transfer of data begins.");
                writer.println("Algorithm:A process or set of rules to be followed.");
            } catch (IOException e) { e.printStackTrace(); }
        }
    }

    /**
     * Fetches data from the text file.
     * Simulates a 1000ms delay to represent slow network latency.
     */
    public String fetchFromCloud(String key) {
        // Artificial delay to demonstrate the slowness of disk/cloud access
        try { Thread.sleep(1000); } catch (InterruptedException e) {}

        try (Scanner scanner = new Scanner(new File(fileName))) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine();
                if (line.contains(":")) {
                    String[] parts = line.split(":");
                    // Case-insensitive search to find the matching key
                    if (parts[0].equalsIgnoreCase(key)) return parts[1];
                }
            }
        } catch (FileNotFoundException e) { return null; }
        return null; // Return null if the key is not found in the file
    }
}