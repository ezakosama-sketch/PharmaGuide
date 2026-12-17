package com.pharmaguide360.gui.components;

import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;

/**
 * Pure programmatic JavaFX vector icon factory built from {@link SVGPath} shapes
 * (zero external image/SVG files, zero CSS).
 */
public final class AppIcons {
    public enum IconType {
        LOGO_CROSS("M9 2h6v7h7v6h-7v7H9v-7H2V9h7V2z"),
        DASHBOARD("M3 3h8v8H3V3zm10 0h8v5h-8V3zM3 13h8v8H3v-8zm10-3h8v11h-8V10z"),
        CALENDAR("M7 2v2H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2h-2V2h-2v2H9V2H7zm12 8H5v10h14V10z"),
        MEDICINE("M4.22 11.29l7.07-7.07a5 5 0 0 1 7.07 7.07l-7.07 7.07a5 5 0 0 1-7.07-7.07zm3.54-.71l5.66 5.66 3.53-3.54a3 3 0 0 0-4.24-4.24L7.76 10.58z"),
        HISTORY("M9 2h6a2 2 0 0 1 2 2h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2a2 2 0 0 1 2-2zm0 2v2h6V4H9zm-2 7h10v2H7v-2zm0 4h7v2H7v-2z"),
        PRESCRIPTION("M5 3h10l4 4v14H5V3zm9 1.5V8h3.5L14 4.5zM8 11h8v2H8v-2zm0 4h6v2H8v-2z"),
        PHARMACY("M4 4h16v3H4V4zm1 5h14v11H5V9zm6 2v3H8v2h3v3h2v-3h3v-2h-3v-3h-2z"),
        CART("M7 18a2 2 0 1 0 0 4 2 2 0 0 0 0-4zm10 0a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM2 3h3l2.6 10.4A2 2 0 0 0 9.5 15h8.2a2 2 0 0 0 1.9-1.4L21 7H6.2l-.7-3H2V3z"),
        USERS("M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zm-7 8a7 7 0 0 1 14 0H5z"),
        DOCTOR("M12 2a4 4 0 1 1 0 8 4 4 0 0 1 0-8zm-7 17a7 7 0 0 1 14 0H5zm6-4h2v2h2v2h-2v2h-2v-2H9v-2h2v-2z"),
        INVENTORY("M3 5l9-3 9 3v14l-9 3-9-3V5zm9 1.1L5.8 8.2 12 10.3l6.2-2.1L12 6.1zm-7 4v7.4l6 2v-7.4l-6-2zm14 0l-6 2v7.4l6-2v-7.4z"),
        ORDERS("M4 4h16v16H4V4zm3 4v2h10V8H7zm0 4v2h10v-2H7zm0 4v2h6v-2H7z"),
        SHIELD("M12 2L4 5v6.1c0 5 3.4 9.7 8 10.9 4.6-1.2 8-5.9 8-10.9V5l-8-3zm-1 13l-3.5-3.5 1.4-1.4L11 12.2l4.6-4.6 1.4 1.4L11 15z"),
        CHART("M4 19h16v2H4v-2zm2-3h3V9H6v7zm5 0h3V5h-3v11zm5 0h3v-5h-3v5z"),
        AUDIT("M12 2a10 10 0 1 0 10 10A10 10 0 0 0 12 2zm1 11h4v-2h-3V6h-2v7z"),
        BACKUP("M12 3C7 3 3 4.8 3 7v10c0 2.2 4 4 9 4s9-1.8 9-4V7c0-2.2-4-4-9-4zm0 2c4.1 0 7 1.2 7 2s-2.9 2-7 2-7-1.2-7-2 2.9-2 7-2zm0 14c-4.1 0-7-1.2-7-2v-2.2c1.8.8 4.3 1.2 7 1.2s5.2-.4 7-1.2V17c0 .8-2.9 2-7 2z"),
        PROFILE("M12 12a4.5 4.5 0 1 0-4.5-4.5A4.5 4.5 0 0 0 12 12zm0 2c-4.4 0-8 2.2-8 5v2h16v-2c0-2.8-3.6-5-8-5z"),
        LOGOUT("M10 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h5v-2H5V5h5V3zm6.6 5.6L15.2 10l2.1 2H9v2h8.3l-2.1 2 1.4 1.4L21 13l-4.4-4.4z"),
        SEARCH("M10 2a8 8 0 1 0 4.9 14.3l4.4 4.4 1.4-1.4-4.4-4.4A8 8 0 0 0 10 2zm0 2a6 6 0 1 1 0 12 6 6 0 0 1 0-12z"),
        HEART_PULSE("M12 21s-7.5-4.7-9.6-9.1C.8 8.4 2.7 4 6.5 4c2.1 0 3.9 1.1 5.5 3 1.6-1.9 3.4-3 5.5-3C21.3 4 23.2 8.4 21.6 11.9 19.5 16.3 12 21 12 21z"),
        CHECK_CIRCLE("M12 2a10 10 0 1 0 10 10A10 10 0 0 0 12 2zm-1.2 14.2L6.8 12.2l1.4-1.4 2.6 2.6 5-5 1.4 1.4-6.4 6.4z"),
        EMPTY("M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zm0 4v10h14V8H5zm4 3h6v2H9v-2z");

        private final String pathData;

        IconType(String pathData) {
            this.pathData = pathData;
        }

        public String getPathData() {
            return pathData;
        }
    }

    private AppIcons() {
    }

    public static Node icon(IconType type, double size, Color color) {
        SVGPath svg = new SVGPath();
        svg.setContent(type.getPathData());
        svg.setFill(color);
        double scale = size / 24.0;
        svg.setScaleX(scale);
        svg.setScaleY(scale);

        StackPane box = new StackPane(svg);
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        return box;
    }
}
