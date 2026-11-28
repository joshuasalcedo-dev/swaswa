package io.joshuasalcedo.swaswa.demo;

import io.joshuasalcedo.swaswa.app.SwaApplication;
import io.joshuasalcedo.swaswa.design.ColorMode;
import io.joshuasalcedo.swaswa.design.DesignStyle;
import io.joshuasalcedo.swaswa.ffi.WindowOptions;
import io.joshuasalcedo.swaswa.html.HtmlElement;
import io.joshuasalcedo.swaswa.html.Node;
import io.joshuasalcedo.swaswa.html.Text;
import io.joshuasalcedo.swaswa.react.ReactEvent;
import io.joshuasalcedo.swaswa.component.button.ShadcnButton;
import io.joshuasalcedo.swaswa.component.dialog.ShadcnDialog;
import io.joshuasalcedo.swaswa.component.dialog.ShadcnDialogContent;
import io.joshuasalcedo.swaswa.component.dialog.ShadcnDialogTitle;
import io.joshuasalcedo.swaswa.component.input.ShadcnInput;
import io.joshuasalcedo.swaswa.ui.chat.ChatEvent;
import io.joshuasalcedo.swaswa.ui.chat.ChatService;
import io.joshuasalcedo.swaswa.ui.chat.ChatTypes.ChatMessage;
import io.joshuasalcedo.swaswa.ui.chat.ChatTypes.ChatPage;
import io.joshuasalcedo.swaswa.ui.chat.ChatTypes.ChatPerson;
import io.joshuasalcedo.swaswa.ui.chat.ChatTypes.Conversation;
import io.joshuasalcedo.swaswa.ui.chat.ChatTypes.LastMessage;
import io.joshuasalcedo.swaswa.ui.chat.ChatTypes.OutgoingMessage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Chat demo built with core's app lifecycle and shadcn's Java component wrappers. */
public class ChatDemo extends SwaApplication {
    private final Conversations conversations = new Conversations();
    private final Box sidebar = box("aside");
    private final Box conversationList = box("div");
    private final Box messages = box("main");
    private final Box heading = box("header");
    private final ShadcnDialog settings = new ShadcnDialog();
    private final ShadcnInput search = new ShadcnInput();
    private final ShadcnInput draftInput = new ShadcnInput();
    private String selectedId = "ana";
    private String draft = "";
    private String query = "";

    public static void main(String[] args) { launch(args); }

    @Override protected WindowOptions window() { return WindowOptions.html("").size(1100, 760); }

    @Override protected void build() {
        setTitle("swaswa chat");
        styleRoot();
        sidebar.getStyle().set("width", "290px").set("min-width", "250px").set("padding", "20px")
                .set("border-right", "1px solid var(--border)").set("background", "var(--card)");
        sidebar.add(new Text("swaswa"));
        search.setPlaceholder("Search conversations");
        search.getStyle().set("width", "100%").set("margin", "18px 0");
        search.onChange(e -> { query = value(e); renderConversations(); });
        sidebar.add(search, conversationList);
        heading.getStyle().set("display", "flex").set("align-items", "center").set("justify-content", "space-between")
                .set("padding", "18px 24px").set("border-bottom", "1px solid var(--border)");
        messages.getStyle().set("flex", "1").set("overflow", "auto").set("padding", "24px");
        Box workspace = box("section");
        workspace.getStyle().set("display", "flex").set("flex-direction", "column").set("min-width", "0").set("flex", "1");
        workspace.add(heading, messages, composer());
        Box shell = box("div");
        shell.getStyle().set("display", "flex").set("height", "100vh").set("font-family", "var(--font-sans, system-ui)")
                .set("background", "var(--background)").set("color", "var(--foreground)");
        shell.add(sidebar, workspace);
        getMain().add(shell, settings());
        renderConversations();
        renderConversation();
    }

    private void styleRoot() {
        getStyle().set("margin", "0").set("--font-sans", "Inter, ui-sans-serif, system-ui, sans-serif");
        getMain().getStyle().set("margin", "0");
    }

    private Node composer() {
        Box row = box("footer");
        row.getStyle().set("display", "flex").set("gap", "10px").set("padding", "18px 24px")
                .set("border-top", "1px solid var(--border)");
        draftInput.setPlaceholder("Write a message...");
        draftInput.setValue(draft);
        draftInput.getStyle().set("flex", "1");
        draftInput.onChange(e -> draft = value(e));
        ShadcnButton send = button("Send", ShadcnButton.Variant.DEFAULT);
        send.onClick(e -> sendDraft());
        row.add(draftInput, send);
        return row;
    }

    private Node settings() {
        ShadcnDialogContent content = new ShadcnDialogContent();
        content.setShowCloseButton(false);
        content.getStyle().set("width", "min(460px, calc(100vw - 40px))").set("padding", "24px");
        content.add(new ShadcnDialogTitle("Appearance settings"));
        content.add(new Text("Design style"));
        Box styles = box("div");
        styles.getStyle().set("display", "flex").set("flex-wrap", "wrap").set("gap", "8px").set("margin", "12px 0 20px");
        for (DesignStyle style : DesignStyle.values()) {
            ShadcnButton choice = button(styleLabel(style), getDesignSpec().style() == style ? ShadcnButton.Variant.DEFAULT : ShadcnButton.Variant.OUTLINE);
            choice.onClick(e -> { setDesignStyle(style); refreshSettings(styles, true); });
            styles.add(choice);
        }
        content.add(styles, new Text("Color mode"));
        Box modes = box("div");
        modes.getStyle().set("display", "flex").set("gap", "8px").set("margin", "12px 0 22px");
        for (ColorMode mode : ColorMode.values()) {
            ShadcnButton choice = button(title(mode.name()), getDesignSpec().colorMode() == mode ? ShadcnButton.Variant.DEFAULT : ShadcnButton.Variant.OUTLINE);
            choice.onClick(e -> { setColorMode(mode); refreshSettings(modes, false); });
            modes.add(choice);
        }
        ShadcnButton close = button("Close", ShadcnButton.Variant.OUTLINE);
        close.getStyle().set("margin-left", "auto");
        close.onClick(e -> settings.setOpen(false));
        Box footer = box("div"); footer.getStyle().set("display", "flex").set("justify-content", "flex-end"); footer.add(close);
        content.add(footer);
        settings.setModal(true).add(content);
        settings.onOpenChange(open -> {}); // Dialog handles Escape and outside dismissal; open state remains component-owned.
        return settings;
    }

    private void refreshSettings(Box group, boolean styles) {
        group.removeAll();
        if (styles) {
            for (DesignStyle style : DesignStyle.values()) {
                ShadcnButton choice = button(styleLabel(style), getDesignSpec().style() == style ? ShadcnButton.Variant.DEFAULT : ShadcnButton.Variant.OUTLINE);
                choice.onClick(e -> { setDesignStyle(style); refreshSettings(group, true); }); group.add(choice);
            }
        } else {
            for (ColorMode mode : ColorMode.values()) {
                ShadcnButton choice = button(title(mode.name()), getDesignSpec().colorMode() == mode ? ShadcnButton.Variant.DEFAULT : ShadcnButton.Variant.OUTLINE);
                choice.onClick(e -> { setColorMode(mode); refreshSettings(group, false); }); group.add(choice);
            }
        }
    }

    private void renderConversations() {
        conversationList.removeAll();
        for (String id : List.of("ana", "team")) {
            String name = id.equals("ana") ? "Ana Reyes" : "Team";
            String preview = conversations.preview(id);
            if (!(name.toLowerCase().contains(query.toLowerCase()) || preview.toLowerCase().contains(query.toLowerCase()))) continue;
            ShadcnButton item = button(name + "\n" + preview, id.equals(selectedId) ? ShadcnButton.Variant.SECONDARY : ShadcnButton.Variant.GHOST);
            item.getStyle().set("width", "100%").set("height", "auto").set("justify-content", "flex-start").set("white-space", "pre-line").set("text-align", "left").set("padding", "12px");
            item.onClick(e -> { selectedId = id; renderConversations(); renderConversation(); });
            conversationList.add(item);
        }
    }

    private void renderConversation() {
        heading.removeAll();
        heading.add(new Text(selectedId.equals("ana") ? "Ana Reyes" : "Team"));
        ShadcnButton settingsButton = button("Settings", ShadcnButton.Variant.OUTLINE);
        settingsButton.onClick(e -> settings.setOpen(true));
        heading.add(settingsButton);
        messages.removeAll();
        for (ChatMessage message : conversations.messages.getOrDefault(selectedId, List.of())) {
            Box bubble = box("div");
            bubble.getStyle().set("max-width", "70%").set("padding", "12px 16px").set("margin", "10px 0")
                    .set("margin-left", message.senderId().equals("me") ? "auto" : "0")
                    .set("border-radius", "14px").set("background", message.senderId().equals("me") ? "var(--primary)" : "var(--muted)")
                    .set("color", message.senderId().equals("me") ? "var(--primary-foreground)" : "var(--foreground)");
            bubble.add(new Text(message.text())); messages.add(bubble);
        }
    }

    private void sendDraft() {
        String text = draft.trim(); if (text.isEmpty()) return;
        conversations.sendMessage(new OutgoingMessage(selectedId, text, List.of(), null, "client-" + System.nanoTime())).thenAccept(message -> {
            draft = ""; draftInput.setValue(""); renderConversation(); renderConversations();
        });
    }

    private static String value(ReactEvent e) { String v = e.value(); return v == null ? "" : v; }
    private static String title(String value) { return value.charAt(0) + value.substring(1).toLowerCase(); }
    private static String styleLabel(DesignStyle style) { return switch (style) { case NATIVE -> "Native"; case MICROSOFT -> "Microsoft"; case MAC_IOS -> "Mac / iOS"; case WEB_SHADCN -> "Web (shadcn)"; }; }
    private static ShadcnButton button(String text, ShadcnButton.Variant variant) { return new ShadcnButton(text).setVariant(variant).setType(ShadcnButton.Type.BUTTON); }
    private static Box box(String tag) { return new Box(tag); }
    private static final class Box extends HtmlElement<Box> { Box(String tag) { super(tag, false); } }

    /** Two in-memory conversations. Ana replies after a short typing delay. */
    static final class Conversations implements ChatService {
        private final Map<String, List<ChatMessage>> messages = new ConcurrentHashMap<>();
        private final List<Consumer<ChatEvent>> windows = new CopyOnWriteArrayList<>();
        private int next = 100;
        Conversations() {
            messages.put("ana", new CopyOnWriteArrayList<>(List.of(ChatMessage.text("a1", "ana", "Hi! Is the order ready?"), ChatMessage.text("a2", "me", "Almost: it ships this afternoon."))));
            messages.put("team", new CopyOnWriteArrayList<>(List.of(ChatMessage.text("t1", "bo", "Standup in 5"))));
        }
        String preview(String id) { List<ChatMessage> list = messages.get(id); return list.getLast().text(); }
        @Override public CompletableFuture<ChatPage<Conversation>> loadConversations(String cursor, String category) {
            return CompletableFuture.completedFuture(ChatPage.of(List.of(conversation("ana", "Ana Reyes"), conversation("team", "Team"))));
        }
        private Conversation conversation(String id, String title) { ChatMessage last = messages.get(id).getLast(); return new Conversation(id, title, new LastMessage(last.text(), last.senderId().equals("me"), last.sentAt()), 0); }
        @Override public CompletableFuture<ChatPage<ChatMessage>> loadMessages(String id, String cursor) { return CompletableFuture.completedFuture(ChatPage.of(new ArrayList<>(messages.getOrDefault(id, List.of())))); }
        @Override public CompletableFuture<ChatMessage> sendMessage(OutgoingMessage out) {
            ChatMessage stored = new ChatMessage("m" + next++, "me", null, out.text(), Instant.now(), "sent", null, out.replyTo(), null, null, null, out.clientId());
            messages.computeIfAbsent(out.conversationId(), k -> new CopyOnWriteArrayList<>()).add(stored);
            if (out.conversationId().equals("ana")) answer(out.text());
            return CompletableFuture.completedFuture(stored);
        }
        private void answer(String what) {
            ChatPerson ana = new ChatPerson("ana", "Ana Reyes"); windows.forEach(w -> w.accept(new ChatEvent.Typing("ana", ana, true)));
            CompletableFuture.delayedExecutor(1200, TimeUnit.MILLISECONDS).execute(() -> {
                ChatMessage reply = ChatMessage.text("m" + next++, "ana", "You said \"" + what + "\". Thanks!");
                messages.get("ana").add(reply); windows.forEach(w -> w.accept(new ChatEvent.MessageReceived("ana", reply)));
            });
        }
        @Override public void events(Consumer<ChatEvent> emit) { windows.add(emit); }
    }
}

