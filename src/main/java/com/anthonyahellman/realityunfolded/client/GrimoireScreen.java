package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.grimoire.GrimoireData;
import com.anthonyahellman.realityunfolded.network.GrimoireStatePacket;
import com.anthonyahellman.realityunfolded.network.ModNetwork;
import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.*;

/** Stable freeform graph editor foundation. Word behavior remains registry/runtime-owned. */
public final class GrimoireScreen extends Screen {
    private static final int GOLD = 0xFFC6A163, GOLD_DIM = 0xFF745634;
    private static final int INK = 0xFF100C19, PANEL = 0xFF201629, TEXT = 0xFFF3E7D4;
    private static final int MUTED = 0xFFBEADC9, VIOLET = 0xFFB882FF;
    private static final int NODE_WIDTH = 106, NODE_HEIGHT = 34;
    private static final double MIN_ZOOM = 0.005D, MAX_ZOOM = 2.0D;
    private static final int PALETTE_ROW_HEIGHT = GrimoireLayout.ROW_HEIGHT;
    private GrimoireLayout layout;
    private boolean paletteOpen = true, inspectorOpen, initialized, rebuildRequested;
    private GrimoireLayout.Panel lastPanel = GrimoireLayout.Panel.WORDS;
    private int detailScroll;
    private double palettePressX, palettePressY;
    private boolean paletteMoved;
    private final Map<Integer, Draft> drafts = new HashMap<>();
    private final Map<Integer, Draft> pendingSaves = new HashMap<>();
    private Button categoryButton, wordsToggle, detailsToggle;
    private SpellGraphAnalysis.Summary summary;
    private String summaryKey = "";
    private record Draft(String name, String graph) {}
    private int paletteWidth() { return layout.words().w(); }
    private int headerTop() { return layout.canvas().y(); }
    private int portRadius() { return Math.max(1, Math.min(5, scaled(5))); }

    private final List<GrimoireData.SpellSlot> slots = new ArrayList<>();
    private final List<Button> slotButtons = new ArrayList<>();
    private final List<SpellWordPresentation> presentations = WordRegistry.presentations();
    private SpellGraphDraft graph = new SpellGraphDraft();
    private EditBox searchBox;
    private EditBox nameBox;
    private Button setRootButton;
    private Button parameterMinusButton;
    private Button parameterPlusButton;
    private Button deleteButton;
    private int selectedSlot;
    private int editingSlot;
    private int selectedNode = -1;
    private int paletteScroll;
    private String selectedCategory = "ALL";
    private String status = "Click or drag a glyph to begin.";
    private int statusColor = 0xFFC8B9DB;
    private double panX = 36.0D;
    private double panY = 28.0D;
    private double zoom = 1.0D;
    private SpellWordPresentation paletteDrag;
    private int draggingNode = -1;
    private double dragNodeOffsetX;
    private double dragNodeOffsetY;
    private boolean panning;
    private int pendingWireNode = -1;
    private SpellPort pendingWirePort;

    public GrimoireScreen(GrimoireStatePacket state) {
        super(Component.translatable("screen.reality_unfolded.grimoire"));
        applySnapshot(state);
        editingSlot = selectedSlot;
        status = state.message();
        statusColor = state.valid() ? 0xFF86D9B0 : 0xFFE4B06A;
    }

    @Override
    protected void init() {
        String draftName = nameBox == null ? null : nameBox.getValue();
        String query = searchBox == null ? "" : searchBox.getValue();
        if (!initialized) inspectorOpen = GrimoireLayout.isWide(width);
        if (!GrimoireLayout.isWide(width) && paletteOpen && inspectorOpen) {
            paletteOpen = lastPanel != GrimoireLayout.Panel.DETAILS;
            inspectorOpen = !paletteOpen;
        }
        var previous = layout == null ? null : layout.canvas();
        layout = GrimoireLayout.calculate(width, height, paletteOpen, inspectorOpen, lastPanel);
        if (previous != null) {
            panX += (layout.canvas().w() - previous.w()) / 2.0;
            panY += (layout.canvas().h() - previous.h()) / 2.0;
        }
        clearWidgets();
        setFocused(null);
        slotButtons.clear();
        paletteDrag = null;
        draggingNode = -1;
        panning = false;
        var search = layout.search();
        searchBox = new EditBox(font, search.x(), search.y(), Math.max(1, search.w()),
            Math.max(1, search.h()), Component.literal("Find a word"));
        searchBox.setHint(Component.literal("Find a word..."));
        searchBox.setTextColor(TEXT);
        searchBox.setValue(query);
        searchBox.visible = search.visible() && paletteOpen;
        searchBox.setResponder(ignored -> { paletteScroll = 0; });
        addRenderableWidget(searchBox);
        var cat = layout.categories();
        categoryButton = button(cat, "All words", ignored -> {
            List<String> values = categories();
            int i = values.indexOf(selectedCategory);
            selectedCategory = values.get(Math.floorMod(i + (hasShiftDown() ? -1 : 1), values.size()));
            paletteScroll = 0;
            refreshCategoryButtons();
        });
        categoryButton.visible = paletteOpen && cat.visible();
        categoryButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
            Component.literal("Change category (Shift: previous)")));

        var tools = layout.headerButtons();
        wordsToggle = button(tools[0], paletteOpen ? "Words -" : "Words +", ignored -> toggle(GrimoireLayout.Panel.WORDS));
        button(tools[1], "-", ignored -> zoomAtCenter(0.85));
        button(tools[2], "Fit", ignored -> fitGraph())
            .setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Fit all glyphs. Scroll to zoom; middle drag to pan.")));
        button(tools[3], "+", ignored -> zoomAtCenter(1.18));
        detailsToggle = button(tools[4], inspectorOpen ? "Details -" : "Details +", ignored -> toggle(GrimoireLayout.Panel.DETAILS));

        var n = layout.name();
        nameBox = new EditBox(font, n.x(), n.y(), Math.max(1, n.w()), Math.max(1, n.h()), Component.literal("Spell name"));
        nameBox.setHint(Component.literal("Spell name"));
        nameBox.setTextColor(TEXT);
        nameBox.setMaxLength(GrimoireData.MAX_NAME_LENGTH);
        addRenderableWidget(nameBox);
        button(layout.save(), "Save", ignored -> save(false));
        button(layout.activate(), "Save + use", ignored -> save(true));
        for (int i = 0; i < GrimoireData.SLOT_COUNT; i++) {
            int slot = i;
            slotButtons.add(button(layout.slot(i, GrimoireData.SLOT_COUNT), "", ignored -> loadSlot(slot)));
        }

        var a = layout.inspectorActions();
        int half = Math.max(1, (a.w() - 2) / 2);
        setRootButton = button(a.slice(0, 0, half, a.h()), "Start", ignored -> setRoot());
        deleteButton = button(a.slice(half + 2, 0, half, a.h()), "Remove", ignored -> deleteSelected());
        var pr = layout.parameter();
        int adjust = Math.min(20, pr.w() / 4);
        parameterMinusButton = button(pr.slice(0, 0, adjust, pr.h()), "-", ignored -> adjustParameter(-1));
        parameterPlusButton = button(pr.slice(pr.w() - adjust, 0, adjust, pr.h()), "+", ignored -> adjustParameter(1));

        if (!initialized) {
            loadEditingSlot();
            initialized = true;
            fitGraph();
        } else if (draftName != null) nameBox.setValue(draftName);
        paletteScroll = Math.max(0, Math.min(paletteScroll, filteredWords().size() - paletteVisibleRows()));
        wordsToggle.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Find and place spell glyphs")));
        detailsToggle.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Inspect the selected glyph and adjust its parameters")));
        refreshSlotButtons();
        refreshCategoryButtons();
        updateInspectorControls();
    }

    private Button button(GrimoireLayout.Rect r, String label, Button.OnPress action) {
        Button result = new GrimoireButton(r, label, action);
        result.visible = r.visible();
        return addRenderableWidget(result);
    }

    /** Vanilla button interaction/narration with grimoire-themed rendering. */
    private final class GrimoireButton extends Button {
        private GrimoireButton(GrimoireLayout.Rect r, String label, OnPress action) {
            super(r.x(), r.y(), Math.max(1, r.w()), Math.max(1, r.h()),
                Component.literal(label), action, DEFAULT_NARRATION);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean highlighted = active && isHoveredOrFocused();
            var r = new GrimoireLayout.Rect(x, y, w, h);
            frame(g, r, !active ? 0xFF1C1623 : highlighted ? 0xFF503268 : 0xFF30213E);
            if (highlighted && w > 4 && h > 4) g.hLine(x+2, x+w-3, y+1, GOLD);
            g.drawCenteredString(font, trim(getMessage().getString(), w-4), x+w/2,
                y+Math.max(0,(h-8)/2), active ? TEXT : MUTED);
        }
    }

    private void toggle(GrimoireLayout.Panel panel) {
        lastPanel = panel;
        if (panel == GrimoireLayout.Panel.WORDS) {
            paletteOpen = !paletteOpen;
            if (paletteOpen && !GrimoireLayout.isWide(width)) inspectorOpen = false;
        } else {
            inspectorOpen = !inspectorOpen;
            if (inspectorOpen && !GrimoireLayout.isWide(width)) paletteOpen = false;
        }
        // Do not mutate Screen.children while vanilla dispatches a button click.
        rebuildRequested = true;
    }

    @Override public void tick() {
        super.tick();
        if (rebuildRequested) {
            rebuildRequested = false;
            init();
        }
    }

    private void zoomAtCenter(double factor) {
        var r = layout.canvas();
        zoomAt(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0, factor);
    }

    private void zoomAt(double x, double y, double factor) {
        double wx = screenToWorldX(x), wy = screenToWorldY(y);
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * factor));
        panX = x - paletteWidth() - wx * zoom;
        panY = y - headerTop() - wy * zoom;
    }

    private void fitGraph() {
        var r = layout.canvas();
        if (graph.nodes().isEmpty()) { zoom = 1; panX = 18; panY = 22; return; }
        int x1 = Integer.MAX_VALUE, y1 = Integer.MAX_VALUE, x2 = Integer.MIN_VALUE, y2 = Integer.MIN_VALUE;
        for (var node : graph.nodes()) {
            x1 = Math.min(x1, node.x()); y1 = Math.min(y1, node.y());
            x2 = Math.max(x2, node.x() + NODE_WIDTH); y2 = Math.max(y2, node.y() + NODE_HEIGHT);
        }
        zoom = Math.max(MIN_ZOOM, Math.min(1.4, Math.min((r.w() - 24.0) / (x2 - x1),
            (r.h() - 24.0) / (y2 - y1))));
        panX = (r.w() - (x2 - x1) * zoom) / 2 - x1 * zoom;
        panY = (r.h() - (y2 - y1) * zoom) / 2 - y1 * zoom;
    }

    private List<String> categories() {
        Set<String> values = new LinkedHashSet<>();
        values.add("ALL");
        presentations.forEach(word -> values.add(word.category()));
        return List.copyOf(values);
    }

    private String displayCategory(String value) {
        String normalized = value.toLowerCase(Locale.ROOT).replace('_', ' ');
        return normalized.isEmpty() ? normalized
            : Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
    }

    private void refreshCategoryButtons() {
        if (categoryButton != null) categoryButton.setMessage(Component.literal(
            trim(displayCategory(selectedCategory) + " >", Math.max(1, layout.categories().w() - 8))));
    }

    private List<SpellWordPresentation> filteredWords() {
        String query = searchBox == null ? "" : searchBox.getValue().strip().toLowerCase(Locale.ROOT);
        return presentations.stream()
            .filter(word -> selectedCategory.equals("ALL") || word.category().equals(selectedCategory))
            .filter(word -> query.isEmpty() || (word.displayName() + " " + word.category() + " "
                + word.subcategory() + " " + word.description()).toLowerCase(Locale.ROOT).contains(query))
            .sorted(Comparator.comparingInt((SpellWordPresentation word) ->
                word.displayName().equalsIgnoreCase(query) ? 0 :
                    word.displayName().toLowerCase(Locale.ROOT).startsWith(query) ? 1 : 2)
                .thenComparing(SpellWordPresentation::category)
                .thenComparing(SpellWordPresentation::displayName)).toList();
    }

    private int paletteVisibleRows() { return layout.visibleRows(); }

    private Draft currentDraft() {
        return new Draft(nameBox.getValue(), SpellGraphCodec.encode(graph));
    }

    private void loadSlot(int slot) {
        if (slot == editingSlot) return;
        Draft local = currentDraft();
        var saved = slots.get(editingSlot);
        if (!local.name().equals(saved.name()) || !local.graph().equals(saved.graph())) drafts.put(editingSlot, local);
        else drafts.remove(editingSlot);
        editingSlot = slot;
        loadEditingSlot();
        fitGraph();
        refreshSlotButtons();
        status = slot == selectedSlot ? "Editing the active spell." : "Editing saved slot " + (slot + 1) + ".";
        statusColor = 0xFFC8B9DB;
    }

    private void loadEditingSlot() {
        if (slots.isEmpty() || nameBox == null) return;
        GrimoireData.SpellSlot slot = slots.get(editingSlot);
        Draft draft = drafts.get(editingSlot);
        nameBox.setValue(draft == null ? slot.name() : draft.name());
        try {
            graph = draft != null ? SpellGraphCodec.decode(draft.graph()) : !slot.graph().isBlank() ? SpellGraphCodec.decode(slot.graph())
                : slot.source().isBlank() ? new SpellGraphDraft()
                : SpellGraphCodec.fromProgram(SpellParser.parse(slot.source(), slot.legacyTargeting()));
        } catch (SpellValidationException exception) {
            graph = new SpellGraphDraft();
            status = "Stored instructions could not be opened safely: " + exception.getMessage();
            statusColor = 0xFFFF7474;
        }
        selectedNode = -1;
        pendingWireNode = -1;
        detailScroll = 0;
        panX = 36;
        panY = 28;
        zoom = 1.0D;
        updateInspectorControls();
    }

    private void save(boolean select) {
        try {
            Draft submitted = currentDraft();
            pendingSaves.put(editingSlot, submitted);
            ModNetwork.saveGraph(editingSlot, submitted.name(), submitted.graph(), select);
            status = "Saving graph instructions on the server...";
            statusColor = 0xFFC8B9DB;
        } catch (IllegalStateException exception) {
            pendingSaves.remove(editingSlot);
            status = "Graph safety limit reached: " + exception.getMessage();
            statusColor = 0xFFFF7474;
        }
    }

    private void setRoot() {
        if (graph.node(selectedNode) != null) graph.setRootId(selectedNode);
        updateInspectorControls();
    }

    private void adjustParameter(int direction) {
        graph.adjustParameter(selectedNode, direction, hasShiftDown());
        updateInspectorControls();
    }

    private void deleteSelected() {
        if (selectedNode < 0) return;
        graph.remove(selectedNode);
        selectedNode = -1;
        pendingWireNode = -1;
        updateInspectorControls();
    }

    private void updateInspectorControls() {
        if (setRootButton == null) return;
        SpellGraphDraft.Node node = graph.node(selectedNode);
        boolean selected = node != null && inspectorOpen && layout.details().visible();
        boolean parameterized = selected && WordRegistry.presentation(node.word()).hasPlayerParameter();
        setRootButton.visible = selected;
        setRootButton.active = selected && graph.rootId() != selectedNode;
        setRootButton.setMessage(Component.literal(selected && graph.rootId() == selectedNode ? "Start" : "Set start"));
        deleteButton.visible = selected;
        parameterMinusButton.visible = parameterized;
        parameterPlusButton.visible = parameterized;
        if (parameterized) {
            var spec = WordRegistry.presentation(node.word()).parameter();
            int value = node.integerArgument();
            parameterMinusButton.active = value > spec.minimum();
            parameterPlusButton.active = value < spec.maximum();
            var hint = net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                WordRegistry.presentation(node.word()).parameterLabel(value) + (spec.step() > 1 ? " (Shift: fine adjustment)" : "")));
            parameterMinusButton.setTooltip(hint); parameterPlusButton.setTooltip(hint);
        }
    }

    public void acceptServerState(GrimoireStatePacket state) {
        // Server snapshots update saved slots; they must never erase an in-flight local edit.
        applySnapshot(state);
        status = state.message();
        statusColor = state.valid() ? 0xFF86D9B0 : 0xFFFF7474;
        for (var entry : pendingSaves.entrySet()) {
            int index = entry.getKey();
            Draft local = index == editingSlot && nameBox != null ? currentDraft() : drafts.get(index);
            var saved = slots.get(index);
            if (state.valid() && saved.graph().equals(entry.getValue().graph())
                && Objects.equals(local, entry.getValue())) {
                drafts.remove(index);
            }
        }
        pendingSaves.entrySet().removeIf(entry -> slots.get(entry.getKey()).graph().equals(entry.getValue().graph()));
        refreshSlotButtons();
    }

    public void acceptServerFeedback(String message, boolean valid, int ignoredManifestations) {
        if (!valid) pendingSaves.clear();
        status = message;
        statusColor = valid ? 0xFF86D9B0 : 0xFFFF7474;
    }

    private void applySnapshot(GrimoireStatePacket state) {
        slots.clear();
        slots.addAll(state.slots());
        while (slots.size() < GrimoireData.SLOT_COUNT) {
            int index = slots.size();
            slots.add(new GrimoireData.SpellSlot("Spell " + (index + 1), "", ""));
        }
        selectedSlot = Math.max(0, Math.min(GrimoireData.SLOT_COUNT - 1, state.selectedSlot()));
    }

    private void refreshSlotButtons() {
        for (int i = 0; i < slotButtons.size(); i++) {
            Button b = slotButtons.get(i);
            String prefix = (i == editingSlot ? "> " : "") + (i + 1) + (i == selectedSlot ? "*" : "");
            String label = b.getWidth() >= 75 ? prefix + " " + slots.get(i).name() : prefix;
            b.setMessage(Component.literal(trim(label, b.getWidth() - 4)));
            b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                slots.get(i).name() + (i == selectedSlot ? " (active)" : "") + (i == editingSlot ? " (editing)" : ""))));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            SpellWordPresentation paletteWord = paletteWordAt(mouseX, mouseY);
            if (paletteWord != null) {
                paletteDrag = paletteWord;
                palettePressX = mouseX; palettePressY = mouseY; paletteMoved = false;
                setFocused(null);
                return true;
            }
            if (insideCanvas(mouseX, mouseY)) {
                setFocused(null);
                PortHit port = outputPortAt(mouseX, mouseY);
                if (port != null) {
                    pendingWireNode = port.nodeId();
                    pendingWirePort = port.port();
                    return true;
                }
                int input = inputNodeAt(mouseX, mouseY);
                if (pendingWireNode >= 0 && input >= 0) {
                    boolean connected = graph.connect(pendingWireNode, pendingWirePort, input);
                    status = connected ? "Glyphs connected." : "Cannot connect these glyphs.";
                    statusColor = connected ? MUTED : 0xFFFF7474;
                    pendingWireNode = -1;
                    return true;
                }
                int node = nodeAt(mouseX, mouseY);
                selectedNode = node;
                detailScroll = 0;
                updateInspectorControls();
                if (node >= 0) {
                    SpellGraphDraft.Node value = graph.node(node);
                    dragNodeOffsetX = screenToWorldX(mouseX) - value.x();
                    dragNodeOffsetY = screenToWorldY(mouseY) - value.y();
                    draggingNode = node;
                } else pendingWireNode = -1;
                return true;
            }
        }
        if ((button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)
            && insideCanvas(mouseX, mouseY)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                PortHit port = outputPortAt(mouseX, mouseY);
                if (port != null) {
                    graph.disconnect(port.nodeId(), port.port());
                    pendingWireNode = -1;
                    status = "Connection removed.";
                    statusColor = MUTED;
                    return true;
                }
            }
            panning = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (paletteDrag != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            paletteMoved |= distanceSquared(mouseX, mouseY, palettePressX, palettePressY) > 16;
            return true;
        }
        if (draggingNode >= 0 && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            graph.move(draggingNode, (int) Math.round(screenToWorldX(mouseX) - dragNodeOffsetX),
                (int) Math.round(screenToWorldY(mouseY) - dragNodeOffsetY));
            return true;
        }
        if (panning) {
            panX += dragX;
            panY += dragY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (paletteDrag != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (insideCanvas(mouseX, mouseY)) {
                addGlyph(paletteDrag, (int)Math.round(screenToWorldX(mouseX) - NODE_WIDTH / 2.0),
                    (int)Math.round(screenToWorldY(mouseY) - NODE_HEIGHT / 2.0), false);
            } else if (!paletteMoved && paletteWordAt(mouseX, mouseY) == paletteDrag) {
                // Click-to-append is optional; dragging still places standalone glyphs.
                var source = graph.node(pendingWireNode >= 0 ? pendingWireNode : selectedNode);
                int wx = (int)screenToWorldX(layout.canvas().x() + layout.canvas().w()/2.0) - NODE_WIDTH/2;
                int wy = (int)screenToWorldY(layout.canvas().y() + layout.canvas().h()/2.0) - NODE_HEIGHT/2;
                if (source != null) { wx = source.x() + NODE_WIDTH + 38; wy = source.y(); }
                addGlyph(paletteDrag, wx, wy, true);
                var added = graph.node(selectedNode);
                if (added != null && (zoom < 0.35 || !insideCanvas(worldToScreenX(added.x()), worldToScreenY(added.y()))
                    || !insideCanvas(worldToScreenX(added.x() + NODE_WIDTH), worldToScreenY(added.y() + NODE_HEIGHT)))) {
                    if (zoom < 0.35) zoom = 0.8;
                    panX = layout.canvas().w()/2.0 - (added.x() + NODE_WIDTH/2.0)*zoom;
                    panY = layout.canvas().h()/2.0 - (added.y() + NODE_HEIGHT/2.0)*zoom;
                }
            }
            paletteDrag = null;
            return true;
        }
        draggingNode = -1;
        panning = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void addGlyph(SpellWordPresentation word, int x, int y, boolean append) {
        int sourceId = pendingWireNode >= 0 ? pendingWireNode : selectedNode;
        var source = graph.node(sourceId);
        SpellPort port = pendingWireNode >= 0 ? pendingWirePort : null;
        if (append && source != null && port == null) {
            var outputs = WordRegistry.presentation(source.word()).outputs();
            if (outputs.size() == 1 && graph.edges().stream().noneMatch(e -> e.from() == sourceId && e.port() == outputs.get(0))) port = outputs.get(0);
        }
        if (append) {
            // Keep quick-added glyphs from covering an existing node; manual placement stays free.
            for (int attempts = 0; attempts < SpellGraphDraft.MAX_NODES; attempts++) {
                boolean occupied = false;
                for (var n : graph.nodes()) {
                    if (Math.abs(n.x()-x) < NODE_WIDTH + 8 && Math.abs(n.y()-y) < NODE_HEIGHT + 8) {
                        occupied = true; break;
                    }
                }
                if (!occupied) break;
                y = y + NODE_HEIGHT + 18;
                if (y > SpellGraphDraft.MAX_COORDINATE) { y = -SpellGraphDraft.MAX_COORDINATE; x -= NODE_WIDTH + 38; }
            }
        }
        var added = graph.add(word.id(), x, y);
        if (added == null) {
            status = "The graph reached its node safety limit.";
            statusColor = 0xFFFF7474;
            return;
        }
        if (source != null && port != null && (append || pendingWireNode >= 0)) {
            boolean connected = graph.connect(sourceId, port, added.id());
            pendingWireNode = -1;
            status = connected ? "Glyph added and connected." : "Glyph added; connection rejected.";
        } else {
            status = graph.nodes().size() == 1 ? "Spell start placed." : "Glyph added. Select an output, then an input.";
        }
        statusColor = MUTED;
        selectedNode = added.id();
        detailScroll = 0;
        updateInspectorControls();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (layout.wordList().contains(mouseX, mouseY)) {
            int maximum = Math.max(0, filteredWords().size() - paletteVisibleRows());
            paletteScroll = Math.max(0, Math.min(maximum, paletteScroll - (int) Math.signum(delta) * 2));
            return true;
        }
        if (layout.inspectorText().contains(mouseX, mouseY)) {
            detailScroll = Math.max(0, Math.min(maxDetailScroll(), detailScroll - (int)Math.signum(delta)*24));
            return true;
        }
        if (insideCanvas(mouseX, mouseY)) {
            if (delta != 0) zoomAt(mouseX, mouseY, delta > 0 ? 1.12 : 0.89);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE)
            && !searchBox.isFocused() && !nameBox.isFocused()) {
            deleteSelected();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && pendingWireNode >= 0) {
            pendingWireNode = -1;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(0, 0, width, height, INK);
        frame(graphics, layout.header(), PANEL);
        frame(graphics, layout.words(), PANEL);
        frame(graphics, layout.canvas(), INK);
        frame(graphics, layout.details(), PANEL);
        frame(graphics, layout.footer(), PANEL);
        var c = layout.canvas();
        if (c.w() > 2 && c.h() > 2) {
            graphics.enableScissor(c.x()+1, c.y()+1, c.right()-1, c.bottom()-1);
            drawGrid(graphics);
            drawConnections(graphics);
            drawPendingWire(graphics, mouseX, mouseY);
            drawNodes(graphics, mouseX, mouseY);
            if (graph.nodes().isEmpty()) {
                graphics.drawCenteredString(font, trim("Choose a glyph to begin", c.w()-8), c.x()+c.w()/2, c.y()+c.h()/2-5, MUTED);
            }
            graphics.disableScissor();
        }
        var list = layout.wordList();
        if (list.visible()) {
            graphics.enableScissor(list.x(), list.y(), list.right(), list.bottom());
            drawPalette(graphics, mouseX, mouseY);
            graphics.disableScissor();
        }
        drawInspector(graphics);
        drawFooter(graphics);
        updateInspectorControls();
        super.render(graphics, mouseX, mouseY, partialTick);
        // A single short help line when hovering; description is available in Details after placement.
        var hover = paletteWordAt(mouseX, mouseY);
        if (hover != null && paletteDrag == null) {
            graphics.renderTooltip(font, Component.literal(trim(hover.displayName() + " - click or drag", width-24)), mouseX, mouseY);
        } else if (layout.status().contains(mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.literal(status), mouseX, mouseY);
        } else if (insideCanvas(mouseX, mouseY) && paletteDrag == null && draggingNode < 0 && !panning && pendingWireNode < 0) {
            var port = outputPortAt(mouseX, mouseY);
            if (port != null) {
                String path = port.port() == SpellPort.TRUE ? "True path" : port.port() == SpellPort.FALSE ? "False path" : "Next glyph";
                graphics.renderTooltip(font, Component.literal(trim(path + " - click to link; right-click to unlink", width-24)), mouseX, mouseY);
            }
        }
        if (paletteDrag != null && paletteMoved) {
            int w = Math.min(108, width - 4);
            int x = Math.max(2, Math.min(width-w-2, mouseX - w/2));
            int y = Math.max(2, Math.min(height-22, mouseY-10));
            frame(graphics, new GrimoireLayout.Rect(x, y, w, 20), 0xEE38254D);
            graphics.drawCenteredString(font, trim(paletteDrag.displayName(), w-8), x+w/2, y+6, TEXT);
        }
    }

    private void frame(GuiGraphics g, GrimoireLayout.Rect r, int fill) {
        if (!r.visible()) return;
        g.fill(r.x(), r.y(), r.right(), r.bottom(), fill);
        g.fill(r.x(), r.y(), r.right(), r.y()+1, GOLD_DIM);
        g.fill(r.x(), r.bottom()-1, r.right(), r.bottom(), GOLD_DIM);
        g.fill(r.x(), r.y(), r.x()+1, r.bottom(), GOLD_DIM);
        g.fill(r.right()-1, r.y(), r.right(), r.bottom(), GOLD_DIM);
        if (r.w() > 12 && r.h() > 12) {
            g.hLine(r.x()+1, r.x()+7, r.y()+1, GOLD);
            g.hLine(r.right()-8, r.right()-2, r.bottom()-2, GOLD);
        }
    }

    private void drawGrid(GuiGraphics g) {
        var c = layout.canvas();
        int step = Math.max(12, scaled(32));
        int x0 = c.x() + Math.floorMod((int)panX, step);
        int y0 = c.y() + Math.floorMod((int)panY, step);
        for (int x = x0; x < c.right(); x += step)
            g.vLine(x, c.y(), c.bottom()-1, 0x202D2141);
        for (int y = y0; y < c.bottom(); y += step)
            g.hLine(c.x(), c.right()-1, y, 0x202D2141);
    }

    private void drawPalette(GuiGraphics g, int mouseX, int mouseY) {
        var r = layout.wordList();
        var filtered = filteredWords();
        paletteScroll = Math.max(0, Math.min(paletteScroll, filtered.size()-paletteVisibleRows()));
        for (int visible = 0; visible < paletteVisibleRows(); visible++) {
            int index = paletteScroll + visible;
            if (index >= filtered.size()) break;
            var word = filtered.get(index);
            int y = r.y() + visible * PALETTE_ROW_HEIGHT;
            boolean hovered = mouseX >= r.x() && mouseX < r.right() && mouseY >= y && mouseY < y + PALETTE_ROW_HEIGHT-1;
            g.fill(r.x(), y, r.right()-5, y+PALETTE_ROW_HEIGHT-1, hovered ? 0xFF513368 : 0xFF2B2038);
            g.drawString(font, word.glyph(), r.x()+4, y+5, VIOLET, false);
            g.drawString(font, trim(word.displayName(), r.w()-29), r.x()+20, y+5, TEXT, false);
        }
        if (filtered.isEmpty()) g.drawString(font, trim("No matching words", r.w()-6), r.x()+3, r.y()+5, MUTED, false);
        if (filtered.size() > paletteVisibleRows() && r.h() > 1) {
            int thumb = Math.max(5, r.h()*paletteVisibleRows()/filtered.size());
            int offset = (r.h()-thumb)*paletteScroll/Math.max(1,filtered.size()-paletteVisibleRows());
            g.fill(r.right()-3, r.y()+offset, r.right()-1, r.y()+offset+thumb, GOLD);
        }
    }

    private void drawConnections(GuiGraphics graphics) {
        for (SpellGraphDraft.Edge edge : graph.edges()) {
            SpellGraphDraft.Node from = graph.node(edge.from());
            SpellGraphDraft.Node to = graph.node(edge.to());
            if (from == null || to == null) continue;
            Point start = outputPoint(from, edge.port());
            Point end = inputPoint(to);
            int color = portColor(edge.port());
            drawWire(graphics, start.x(), start.y(), end.x(), end.y(), color);
        }
    }

    private void drawPendingWire(GuiGraphics graphics, int mouseX, int mouseY) {
        SpellGraphDraft.Node source = graph.node(pendingWireNode);
        if (source == null || pendingWirePort == null) return;
        Point start = outputPoint(source, pendingWirePort);
        drawWire(graphics, start.x(), start.y(), mouseX, mouseY, 0xFFE8CFFF);
    }

    private void drawWire(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        int middle = (x1 + x2) / 2;
        line(graphics, x1, y1, middle, y1, color);
        line(graphics, middle, y1, middle, y2, color);
        line(graphics, middle, y2, x2, y2, color);
    }

    private void line(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        if (x1 == x2) graphics.fill(x1 - 1, Math.min(y1, y2), x1 + 1, Math.max(y1, y2) + 1, color);
        else graphics.fill(Math.min(x1, x2), y1 - 1, Math.max(x1, x2) + 1, y1 + 1, color);
    }

    private void drawNodes(GuiGraphics graphics, int mouseX, int mouseY) {
        for (SpellGraphDraft.Node node : graph.nodes()) {
            int x = worldToScreenX(node.x());
            int y = worldToScreenY(node.y());
            int w = scaled(NODE_WIDTH);
            int h = scaled(NODE_HEIGHT);
            int border = node.id() == selectedNode || node.id() == graph.rootId() ? GOLD : 0xFF756188;
            if (h < 8 || w < 14) {
                graphics.fill(x, y, x+w, y+h, border);
                continue;
            }
            graphics.fill(x+2, y, x+w-2, y+h, border);
            graphics.fill(x, y+2, x+w, y+h-2, border);
            graphics.fill(x+1, y+2, x+w-1, y+h-2, node.id() == selectedNode ? 0xFF513068 : 0xFF2C203C);
            graphics.fill(x+3, y+1, x+w-3, y+h-1, node.id() == selectedNode ? 0xFF513068 : 0xFF2C203C);
            SpellWordPresentation presentation = WordRegistry.presentation(node.word());
            String glyphLabel = presentation.glyph() + " " + presentation.displayName();
            if (h >= 13 && w >= 22) graphics.drawString(font, trim(glyphLabel, w-14), x+7, y+Math.max(2, (h-8)/2-(h>=31 ? 6 : 0)), TEXT, false);
            if (h >= 31 && w >= 60) {
                String detail = node.legacyTargeting() ? "Legacy targeting"
                    : presentation.hasPlayerParameter() ? presentation.parameterLabel(node.integerArgument())
                    : presentation.subcategory();
                graphics.drawString(font, trim(detail, w - 16), x + 7, y + 20, 0xFFB7A5CE, false);
            }
            Point input = inputPoint(node);
            graphics.fill(input.x() - portRadius(), input.y() - portRadius(), input.x() + portRadius(),
                input.y() + portRadius(), 0xFF7B6B91);
            for (SpellPort port : presentation.outputs()) {
                Point output = outputPoint(node, port);
                int color = portColor(port);
                graphics.fill(output.x() - portRadius(), output.y() - portRadius(),
                    output.x() + portRadius(), output.y() + portRadius(), color);
                String label = port == SpellPort.TRUE ? "T" : port == SpellPort.FALSE ? "F" : "";
                if (!label.isEmpty() && h >= 28) {
                    graphics.drawString(font, label, output.x() - 12, output.y() - 4, color, false);
                }
            }
        }
    }

    private int portColor(SpellPort port) {
        return port == SpellPort.FALSE ? 0xFFFF6B6B
            : port == SpellPort.TRUE ? 0xFF55E6A5 : VIOLET;
    }

    private List<net.minecraft.util.FormattedCharSequence> detailLines() {
        var node = graph.node(selectedNode);
        if (node == null) return List.of();
        var word = WordRegistry.presentation(node.word());
        String desc = !node.legacyTargeting() ? word.description()
            : "Legacy targeting. Replace this glyph to use the current targeting rules.";
        return font.split(Component.literal(desc), Math.max(1, layout.inspectorText().w()-8));
    }

    private int maxDetailScroll() {
        return Math.max(0, detailLines().size()*10 + 25 - layout.inspectorText().h());
    }

    private void drawInspector(GuiGraphics g) {
        var r = layout.inspectorText();
        if (!r.visible() || !inspectorOpen) return;
        g.enableScissor(r.x(), r.y(), r.right(), r.bottom());
        var node = graph.node(selectedNode);
        if (node == null) {
            g.drawString(font, trim("Select a glyph", r.w()-6), r.x()+3, r.y()+4, MUTED, false);
        } else {
            var word = WordRegistry.presentation(node.word());
            detailScroll = Math.min(detailScroll, maxDetailScroll());
            int y = r.y()+3-detailScroll;
            g.drawString(font, trim(word.glyph()+" "+word.displayName(), r.w()-6), r.x()+3, y, GOLD, false);
            y += 14;
            for (var line : detailLines()) {
                g.drawString(font, line, r.x()+3, y, TEXT, false);
                y += 10;
            }
            if (node.id() == graph.rootId()) g.drawString(font, "Spell start", r.x()+3, y, GOLD, false);
        }
        g.disableScissor();
        if (node != null) {
            var word = WordRegistry.presentation(node.word());
            var pr = layout.parameter();
            if (word.hasPlayerParameter() && pr.visible()) {
                g.drawCenteredString(font, trim(word.parameterLabel(node.integerArgument()), pr.w()-46),
                    pr.x()+pr.w()/2, pr.y()+Math.max(0,(pr.h()-8)/2), TEXT);
            }
        }
    }

    private void drawFooter(GuiGraphics g) {
        var r = layout.status();
        if (!r.visible()) return;
        // The quote remains informational; authoritative validation happens on save/cast.
        String key = SpellGraphCodec.encode(graph);
        if (!key.equals(summaryKey) || summary == null) {
            summaryKey = key;
            summary = SpellGraphAnalysis.summarize(graph);
        }
        String mana = summary.informationalManaCost() < 0 ? "Mana: --" : "Mana: " + summary.informationalManaCost();
        String loose = summary.disconnectedNodes() > 0 ? " | " + summary.disconnectedNodes() + " loose" : "";
        String line = mana + loose + "  |  " + status;
        g.enableScissor(r.x(), r.y(), r.right(), r.bottom());
        g.drawString(font, trim(line, r.w()-2), r.x(), r.y()+Math.max(0,(r.h()-8)/2), statusColor, false);
        g.disableScissor();
    }

    private SpellWordPresentation paletteWordAt(double mouseX, double mouseY) {
        if (!layout.wordList().contains(mouseX, mouseY)) return null;
        int visible = (int)((mouseY-layout.wordList().y())/PALETTE_ROW_HEIGHT);
        var filtered = filteredWords();
        if (visible >= paletteVisibleRows()) return null;
        int i = paletteScroll + visible;
        return i >= 0 && i < filtered.size() ? filtered.get(i) : null;
    }

    private int nodeAt(double mouseX, double mouseY) {
        List<SpellGraphDraft.Node> nodes = graph.nodes();
        for (int i = nodes.size() - 1; i >= 0; i--) {
            SpellGraphDraft.Node node = nodes.get(i);
            int x = worldToScreenX(node.x());
            int y = worldToScreenY(node.y());
            if (mouseX >= x && mouseX <= x + scaled(NODE_WIDTH)
                && mouseY >= y && mouseY <= y + scaled(NODE_HEIGHT)) return node.id();
        }
        return -1;
    }

    private int inputNodeAt(double mouseX, double mouseY) {
        if (scaled(NODE_HEIGHT) < 8) return -1;
        int hit = -1;
        double best = (portRadius()+2)*(portRadius()+2);
        for (SpellGraphDraft.Node node : graph.nodes()) {
            Point point = inputPoint(node);
            double d = distanceSquared(mouseX, mouseY, point.x(), point.y());
            if (d <= best) { best = d; hit = node.id(); }
        }
        return hit;
    }

    private PortHit outputPortAt(double mouseX, double mouseY) {
        if (scaled(NODE_HEIGHT) < 8) return null;
        PortHit hit = null;
        double best = (portRadius()+2)*(portRadius()+2);
        for (SpellGraphDraft.Node node : graph.nodes()) for (SpellPort port : WordRegistry.presentation(node.word()).outputs()) {
            Point point = outputPoint(node, port);
            double d = distanceSquared(mouseX, mouseY, point.x(), point.y());
            if (d <= best) { best = d; hit = new PortHit(node.id(), port); }
        }
        return hit;
    }

    private Point inputPoint(SpellGraphDraft.Node node) {
        return new Point(worldToScreenX(node.x()), worldToScreenY(node.y()) + scaled(NODE_HEIGHT) / 2);
    }

    private Point outputPoint(SpellGraphDraft.Node node, SpellPort port) {
        List<SpellPort> ports = WordRegistry.presentation(node.word()).outputs();
        int index = Math.max(0, ports.indexOf(port));
        int y = ports.size() == 1 ? NODE_HEIGHT / 2 : index == 0 ? NODE_HEIGHT / 3 : NODE_HEIGHT * 2 / 3;
        return new Point(worldToScreenX(node.x()) + scaled(NODE_WIDTH), worldToScreenY(node.y()) + scaled(y));
    }

    private boolean insideCanvas(double x, double y) {
        return layout.canvas().contains(x, y);
    }

    private int worldToScreenX(int worldX) { return (int) Math.round(paletteWidth() + panX + worldX * zoom); }
    private int worldToScreenY(int worldY) { return (int) Math.round(headerTop() + panY + worldY * zoom); }
    private double screenToWorldX(double screenX) { return (screenX - paletteWidth() - panX) / zoom; }
    private double screenToWorldY(double screenY) { return (screenY - headerTop() - panY) / zoom; }
    private int scaled(int value) { return Math.max(1, (int) Math.round(value * zoom)); }
    private static double distanceSquared(double x1, double y1, double x2, double y2) {
        double x = x1 - x2;
        double y = y1 - y2;
        return x * x + y * y;
    }
    private String trim(String text, int maximumWidth) {
        if (maximumWidth <= 0) return "";
        return font.width(text) <= maximumWidth ? text : font.plainSubstrByWidth(text, Math.max(0, maximumWidth - font.width("…"))) + "…";
    }

    @Override public boolean isPauseScreen() { return false; }
    private record Point(int x, int y) {}
    private record PortHit(int nodeId, SpellPort port) {}
}

