package edu.atlas;

import java.util.HashMap;
import java.util.Map;

public final class LruCache {
    private final int capacity;
    private final Map<String, Entry> entries = new HashMap<>();
    private Entry mostRecent;
    private Entry leastRecent;
    private int hits;
    private int misses;

    public LruCache(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("Cache capacity must be positive");
        this.capacity = capacity;
    }

    public boolean access(String key) {
        Entry entry = entries.get(key);
        if (entry != null) {
            hits++;
            moveToFront(entry);
            return true;
        }
        misses++;
        entry = new Entry(key);
        entries.put(key, entry);
        addToFront(entry);
        if (entries.size() > capacity) removeLeastRecent();
        return false;
    }

    public int size() { return entries.size(); }
    public int hits() { return hits; }
    public int misses() { return misses; }
    public int hitRate() { return hits + misses == 0 ? 0 : hits * 100 / (hits + misses); }

    private void moveToFront(Entry entry) { unlink(entry); addToFront(entry); }
    private void addToFront(Entry entry) {
        entry.next = mostRecent;
        if (mostRecent != null) mostRecent.previous = entry;
        mostRecent = entry;
        if (leastRecent == null) leastRecent = entry;
    }
    private void unlink(Entry entry) {
        if (entry.previous != null) entry.previous.next = entry.next; else mostRecent = entry.next;
        if (entry.next != null) entry.next.previous = entry.previous; else leastRecent = entry.previous;
        entry.previous = null;
        entry.next = null;
    }
    private void removeLeastRecent() {
        Entry evicted = leastRecent;
        unlink(evicted);
        entries.remove(evicted.key);
    }
    private static final class Entry {
        private final String key;
        private Entry previous;
        private Entry next;
        private Entry(String key) { this.key = key; }
    }
}
