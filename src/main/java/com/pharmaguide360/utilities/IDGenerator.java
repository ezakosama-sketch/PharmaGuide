package com.pharmaguide360.utilities;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * Generates unique integer identifiers, one independent sequence per entity type.
 * The generator is serializable so identifiers stay unique after the application restarts.
 */
public class IDGenerator implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Map<String, Integer> counters = new HashMap<>();

    /** Returns the next id of the named sequence, starting at 1. */
    public int nextId(String sequence) {
        int next = counters.getOrDefault(sequence, 0) + 1;
        counters.put(sequence, next);
        return next;
    }

    /** Returns the last id issued for the sequence (0 if none). */
    public int currentId(String sequence) {
        return counters.getOrDefault(sequence, 0);
    }
}
