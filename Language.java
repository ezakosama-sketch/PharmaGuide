package com.pharmaguide360.gui.theme;

import javafx.geometry.NodeOrientation;

/**
 * Supported application languages and their layout orientation.
 */
public enum Language {
    EN("English", NodeOrientation.LEFT_TO_RIGHT),
    AR("العربية", NodeOrientation.RIGHT_TO_LEFT);

    private final String displayName;
    private final NodeOrientation orientation;

    Language(String displayName, NodeOrientation orientation) {
        this.displayName = displayName;
        this.orientation = orientation;
    }

    public String getDisplayName() {
        return displayName;
    }

    public NodeOrientation getOrientation() {
        return orientation;
    }
}
