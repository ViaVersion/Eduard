package com.viaversion.eduard.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.viaversion.eduard.ViaEduardBot;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.section.Section;
import net.dv8tion.jda.api.components.separator.Separator;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.entities.emoji.UnicodeEmoji;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import org.jetbrains.annotations.Nullable;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public class AthenaHelper {
    private static final UnicodeEmoji CHECKMARK = Emoji.fromUnicode("U+2705");
    private static final UnicodeEmoji CROSSMARK = Emoji.fromUnicode("U+274C");
    private static final int MAX_DETECTIONS = 10;
    private static final int MAX_DETECTION_LENGTH = 1024;
    private static final int MAX_TITLE_LENGTH = 256;
    private static final int FOOTER_RESERVE = 200;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public void createOutput(MessageReceivedEvent event, String match, JsonObject athenaData) {
        Container output = buildOutput(match, athenaData);
        if (output == null) {
            return;
        }

        // Don't allow pings
        event.getGuildChannel()
            .sendMessageComponents(output)
            .useComponentsV2()
            .setAllowedMentions(List.of())
            .setMessageReference(event.getMessage()).queue();
    }

    @Nullable
    private static Container buildOutput(@Nullable String match, @Nullable JsonObject athenaData) {
        if (athenaData == null) {
            return null;
        }

        JsonArray detections = athenaData.getAsJsonArray("detections");
        if (detections.isEmpty()) {
            return null;
        }

        String title = "### Log Analysis";
        if (match != null && title.length() + match.length() + 5 <= MAX_TITLE_LENGTH) {
            title += " for " + match;
        }

        List<ContainerChildComponent> children = new ArrayList<>();
        children.add(Section.of(Button.link("https://github.com/Jo0001/Athena", "Athena"), TextDisplay.of(title)));

        // Stay within the text and component limits of a single message
        int remainingLength = Message.MAX_CONTENT_LENGTH_COMPONENT_V2 - title.length() - FOOTER_RESERVE;
        int shown = 0;
        for (JsonElement detection : detections) {
            if (shown == MAX_DETECTIONS || remainingLength < 50) {
                break;
            }

            JsonObject detectionObject = detection.getAsJsonObject();
            String type = detectionObject.get("type").getAsString();
            String message = detectionObject.get("message").getAsString();
            String text = ComponentMessageUtil.truncate("-# " + type + "\n" + message, Math.min(MAX_DETECTION_LENGTH, remainingLength));
            remainingLength -= text.length();
            shown++;

            children.add(Separator.createDivider(Separator.Spacing.SMALL));
            children.add(TextDisplay.of(text));
        }

        UnicodeEmoji containsVia = athenaData.get("containsVia").getAsBoolean() ? CHECKMARK : CROSSMARK;
        String footer = "-# Platform: " + ComponentMessageUtil.truncate(athenaData.getAsJsonObject("platform").get("type").getAsString(), 100)
            + ", contains ViaVersion: " + containsVia.getFormatted();
        if (shown < detections.size()) {
            footer += ", " + (detections.size() - shown) + " more detection(s) not shown";
        }
        children.add(Separator.createDivider(Separator.Spacing.SMALL));
        children.add(TextDisplay.of(footer));

        return Container.of(children).withAccentColor(0x5858ff);
    }

    @Nullable
    public JsonObject sendRequest(String data, String type) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
            .POST(HttpRequest.BodyPublishers.ofString(data))
            .uri(URI.create("https://athena.viaversion.workers.dev/v0/analyze/" + type))
            .header("Content-Type", type.equals("url") ? "application/json" : "text/plain")
            .header("Accept", "application/json")
            .header("User-Agent", "Eduard")
            .timeout(Duration.ofSeconds(2))
            .build();
        return sendRequest(request);
    }

    public int sendProxyRequest(String platformName, String platformVersion) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("https://athena.viaversion.workers.dev/v0/proxy/difference?platform=" + platformName + "&platformstring=" + platformVersion))
            .header("Accept", "text/plain").header("User-Agent", "Eduard")
            .timeout(Duration.ofSeconds(1))
            .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 200) {
            return Integer.parseInt(response.body());
        }
        return -1;
    }

    @Nullable
    private JsonObject sendRequest(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 200) {
            return ViaEduardBot.GSON.fromJson(response.body(), JsonObject.class);
        }
        return null;
    }
}
