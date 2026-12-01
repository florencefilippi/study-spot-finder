package com.studyspotfinder.studyspot.model;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;


public final class SpotTags {

    public static final int MAX_TAGS = 5;
    public static final int MAX_TAG_LENGTH = 20;

   
    private static final Pattern ALLOWED = Pattern.compile("[a-z0-9 -]+");

    private SpotTags() { }

    
    public static String normalize(String raw) {
        List<String> tags = new ArrayList<>();
        if (raw != null) {
            for (String part : raw.split(",")) {
                String tag = part.trim().toLowerCase().replaceAll("\\s+", " ");
                if (tag.isEmpty()) {
                    continue;
                }
                if (tag.length() > MAX_TAG_LENGTH) {
                    throw new IllegalArgumentException(
                            "Each tag must be " + MAX_TAG_LENGTH + " characters or less");
                }
                if (!ALLOWED.matcher(tag).matches()) {
                    throw new IllegalArgumentException(
                            "Tags can only use letters, numbers, spaces and hyphens");
                }
                if (!tags.contains(tag)) {
                    tags.add(tag);
                }
            }
        }
        if (tags.size() > MAX_TAGS) {
            throw new IllegalArgumentException("Use at most " + MAX_TAGS + " tags");
        }
        return String.join(",", tags);
    }

    
    public static List<String> toList(String stored) {
        List<String> tags = new ArrayList<>();
        if (stored != null && !stored.isBlank()) {
            for (String tag : stored.split(",")) {
                if (!tag.isBlank()) {
                    tags.add(tag);
                }
            }
        }
        return tags;
    }

   
    public static String toDisplay(String stored) {
        return String.join(", ", toList(stored));
    }
}
