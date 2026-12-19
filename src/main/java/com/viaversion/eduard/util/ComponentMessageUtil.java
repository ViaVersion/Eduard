package com.viaversion.eduard.util;

import java.awt.Color;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;

public final class ComponentMessageUtil {

    public static Container container(final String message, final Color color) {
        return Container.of(TextDisplay.of(message)).withAccentColor(color);
    }

    public static Container container(final String message) {
        return container(message, Color.GRAY);
    }

    public static String truncate(final String string, final int maxLength) {
        return string.length() <= maxLength ? string : string.substring(0, maxLength - 1) + "…";
    }
}
