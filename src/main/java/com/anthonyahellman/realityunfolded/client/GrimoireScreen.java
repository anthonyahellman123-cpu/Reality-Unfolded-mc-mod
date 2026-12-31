package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.client.GrimoireEditHistory.Draft;
import com.anthonyahellman.realityunfolded.grimoire.GrimoireData;
import com.anthonyahellman.realityunfolded.network.GrimoireStatePacket;
import com.anthonyahellman.realityunfolded.network.ModNetwork;
import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.world.level.storage.LevelResource;
import com.mojang.math.Axis;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.io.IOException;

/** Stable freeform graph editor foundation. Word behavior remains registry/runtime-owned. */
public final class GrimoireScreen extends Screen {
    private static final int GOLD = 0xFFC6A163, GOLD_DIM = 0xFF745634;
    private static final int INK = 0xFF100C19, PANEL = 0xFF201629, TEXT = 0xFFF3E7D4;
    private static final int MUTED = 0xFFBEADC9, VIOLET = 0xFFB882FF;
    private static final int NODE_WIDTH = GrimoireGraphTools.NODE_WIDTH, NODE_HEIGHT = GrimoireGraphTools.NODE_HEIGHT;
    private static final double MIN_ZOOM = 0.005D, MAX_ZOOM = 2.0D;
    private static final int PALETTE_ROW_HEIGHT = GrimoireLayout.ROW_HEIGHT;
    private GrimoireLayout layout;
    private boolean paletteOpen = true, inspectorOpen, initialized, rebuildRequested;
    private GrimoireLayout.Panel lastPanel = GrimoireLayout.Panel.WORDS;
    private int detailScroll;
    private double palettePressX, palettePressY;
    private boolean paletteMoved;
    private final List<GrimoireEditorSlot> editors = new ArrayList<>();
    private final Set<Integer> unreadableSlots = new HashSet<>();
    private GrimoireDraftStore draftStore;
    private Map<Integer, GrimoireEditorSlot.Stored> lastJournal = Map.of();
    private String journalWarning = "";
    private boolean restoring, journalPending;
    private int clientTicks, journalDue;
    private PendingRequest pending;
    private record PendingRequest(int slot, Draft submitted, boolean check, int deadline) {}
    private Button categoryButton, wordsToggle, detailsToggle, undoButton, redoButton,
        revertButton, saveButton, activateButton, checkButton;
    private boolean categoryPicker;
    private int categoryScroll;
    private List<SpellWordPresentation> filteredCache = List.of();
    private String lastQuery = "", lastCategory = "";
    private SpellGraphAnalysis.Summary summary;
    private SpellGraphDraft summaryGraph;
    private long summaryRevision = -1;
    private int paletteWidth() { return layout.words().w(); }
    private int headerTop() { return layout.canvas().y(); }
    private int portRadius() { return Math.max(1, Math.min(5, scaled(5))); }

    private final List<GrimoireData.SpellSlot> slots = new ArrayList<>();
    private final List<Button> slotButtons = new ArrayList<>();
    private final List<SpellWordPresentation> presentations = WordRegistry.presentations();
    private SpellGraphDraft graph = new SpellGraphDraft();
    private EditBox searchBox;
    private EditBox nameBox;
    private EditBox parameterBox;
    private int parameterNode = -1;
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
    private boolean wirePressed, wireDragged;
    private double wirePressX, wirePressY;

    public GrimoireScreen(GrimoireStatePacket state) {
        super(Component.translatable("screen.reality_unfolded.grimoire"));
        applySnapshot(state);
        editingSlot = selectedSlot;
        status = state.message();
        statusColor = state.valid() ? 0xFF86D9B0 : 0xFFE4B06A;
    }

    @Override
    protected void init() {
        if (initialized) { commitParameterEntry(); finishCurrentEdit(); }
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
        searchBox.setResponder(value -> {
            paletteScroll = 0;
            categoryPicker = false;
            if (!value.isBlank()) selectedCategory = "ALL";
            refreshCategoryButtons();
        });
        addRenderableWidget(searchBox);
        var cat = layout.categories();
        categoryButton = button(cat, "All words", ignored -> {
            categoryPicker = !categoryPicker;
            categoryScroll = Math.max(0, categories().indexOf(selectedCategory) - paletteVisibleRows()/2);
            setFocused(null);
            refreshCategoryButtons();
        });
        categoryButton.visible = paletteOpen && cat.visible();
        categoryButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
            Component.literal("Choose a glyph category")));

        var tools = layout.headerButtons();
        wordsToggle = button(tools[0], paletteOpen ? "Words -" : "Words +", ignored -> toggle(GrimoireLayout.Panel.WORDS));
        undoButton = button(tools[1], "Undo", ignored -> history(false));
        redoButton = button(tools[2], "Redo", ignored -> history(true));
        undoButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Undo (Ctrl+Z)")));
        redoButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Redo (Ctrl+Y or Ctrl+Shift+Z)")));
        button(tools[3], "-", ignored -> zoomAtCenter(0.85));
        button(tools[4], "Fit", ignored -> {
            if (hasShiftDown()) arrangeGlyphs();
            else fitGraph();
        }).setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            "Fit all glyphs. Shift-click to arrange; scroll to zoom; middle drag to pan.")));
        button(tools[5], "+", ignored -> zoomAtCenter(1.18));
        checkButton = button(tools[6], "Check", ignored -> check());
        checkButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
            Component.literal("Check the unsaved spell on the server. No cast, mana payment or save.")));
        detailsToggle = button(tools[7], inspectorOpen ? "Details -" : "Details +", ignored -> toggle(GrimoireLayout.Panel.DETAILS));

        var n = layout.name();
        nameBox = new EditBox(font, n.x(), n.y(), Math.max(1, n.w()), Math.max(1, n.h()), Component.literal("Spell name"));
        nameBox.setHint(Component.literal("Spell name"));
        nameBox.setTextColor(TEXT);
        nameBox.setMaxLength(GrimoireData.MAX_NAME_LENGTH);
        addRenderableWidget(nameBox);
        revertButton = button(layout.revert(), "Revert", ignored -> revert());
        revertButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Restore the last server-saved spell (undoable)")));
        saveButton = button(layout.save(), "Save", ignored -> save(false));
        activateButton = button(layout.activate(), "Save + use", ignored -> save(true));
        for (int i = 0; i < GrimoireData.SLOT_COUNT; i++) {
            int slot = i;
            slotButtons.add(button(layout.slot(i, GrimoireData.SLOT_COUNT), "", ignored -> loadSlot(slot)));
        }

        var a = layout.inspectorActions();
        int half = Math.max(1, (a.w() - 2) / 2);
        setRootButton = button(a.slice(0, 0, half, a.h()), "Start", ignored -> setRoot());
        deleteButton = button(a.slice(half + 2, 0, half, a.h()), "Remove", ignored -> deleteSelected());
        deleteButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            "Remove glyph. Shift-click bridges an unambiguous path.")));
        var pr = layout.parameter();
        int adjust = Math.min(20, pr.w() / 4);
        parameterMinusButton = button(pr.slice(0, 0, adjust, pr.h()), "-", ignored -> adjustParameter(-1));
        parameterPlusButton = button(pr.slice(pr.w() - adjust, 0, adjust, pr.h()), "+", ignored -> adjustParameter(1));
        var input = pr.slice(adjust + 2, 0, Math.max(0, pr.w() - 2*adjust - 4), pr.h());
        parameterBox = new EditBox(font, input.x(), input.y(), Math.max(1, input.w()), Math.max(1, input.h()),
            Component.literal("Glyph parameter"));
        parameterBox.setTextColor(TEXT);
        parameterBox.setMaxLength(24);
        parameterBox.visible = false;
        parameterNode = -1;
        addRenderableWidget(parameterBox);

        if (!initialized) {
            initializeEditors();
            initialized = true;
            loadEditingSlot();
            fitGraph();
        } else restoreEditor(editor().current(), false);
        nameBox.setResponder(ignored -> { if (!restoring) captureEdit(true); });
        paletteScroll = Math.max(0, Math.min(paletteScroll, filteredWords().size() - paletteVisibleRows()));
        wordsToggle.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Find and place spell glyphs")));
        detailsToggle.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Inspect the selected glyph and adjust its parameters")));
        refreshSlotButtons();
        refreshCategoryButtons();
        updateInspectorControls();
        updateEditorControls();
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
            int slot = slotButtons.indexOf(this);
            boolean editing = slot >= 0 && slot == editingSlot;
            frame(g, r, !active ? 0xFF1C1623 : highlighted || editing ? 0xFF503268 : 0xFF30213E);
            if (editing && w > 4 && h > 4) g.hLine(x+2, x+w-3, y+h-2, GOLD);
            if (highlighted && w > 4 && h > 4) g.hLine(x+2, x+w-3, y+1, GOLD);
            g.drawCenteredString(font, trim(getMessage().getString(), w-4), x+w/2,
                y+Math.max(0,(h-8)/2), active ? TEXT : MUTED);
        }
    }

    private void toggle(GrimoireLayout.Panel panel) {
        lastPanel = panel;
        categoryPicker = false;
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
        clientTicks++;
        if (pending != null && clientTicks >= pending.deadline()) {
            pending = null;
            status = "Server response timed out. Your draft is preserved.";
            statusColor = 0xFFE4B06A;
            updateEditorControls();
        }
        if (journalPending && clientTicks >= journalDue) flushDrafts();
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
        if (value.equals("ALL")) return "All words";
        String normalized = value.toLowerCase(Locale.ROOT).replace('_', ' ');
        return normalized.isEmpty() ? normalized
            : Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
    }

    private void refreshCategoryButtons() {
        if (categoryButton != null) categoryButton.setMessage(Component.literal(
            trim(displayCategory(selectedCategory) + (categoryPicker ? " ^" : " v"), Math.max(1, layout.categories().w() - 8))));
    }

    private List<SpellWordPresentation> filteredWords() {
        String query = searchBox == null ? "" : searchBox.getValue().strip().toLowerCase(Locale.ROOT);
        if (query.equals(lastQuery) && selectedCategory.equals(lastCategory)) return filteredCache;
        lastQuery = query;
        lastCategory = selectedCategory;
        filteredCache = presentations.stream()
            .filter(word -> selectedCategory.equals("ALL") || word.category().equals(selectedCategory))
            .filter(word -> query.isEmpty() || (word.displayName() + " " + word.category() + " "
                + word.subcategory() + " " + word.description()).toLowerCase(Locale.ROOT).contains(query))
            .sorted(Comparator.comparingInt((SpellWordPresentation word) ->
                word.displayName().equalsIgnoreCase(query) ? 0 :
                    word.displayName().toLowerCase(Locale.ROOT).startsWith(query) ? 1 : 2)
                .thenComparing(SpellWordPresentation::category)
                .thenComparing(SpellWordPresentation::displayName)).toList();
        return filteredCache;
    }

    private int paletteVisibleRows() { return layout.visibleRows(); }

    private GrimoireEditorSlot editor() { return editors.get(editingSlot); }

    private Draft currentDraft() {
        return new Draft(nameBox.getValue(), SpellGraphCodec.encode(graph));
    }

    private GrimoireEditorSlot.Saved savedVersion(int index) {
        GrimoireData.SpellSlot slot = slots.get(index);
        SpellGraphDraft savedGraph;
        try {
            savedGraph = !slot.graph().isBlank() ? SpellGraphCodec.decode(slot.graph())
                : slot.source().isBlank() ? new SpellGraphDraft()
                : SpellGraphCodec.fromProgram(SpellParser.parse(slot.source(), slot.legacyTargeting()));
            unreadableSlots.remove(index);
        } catch (SpellValidationException exception) {
            unreadableSlots.add(index);
            savedGraph = new SpellGraphDraft();
        }
        return new GrimoireEditorSlot.Saved(slot.revision(), new Draft(slot.name(), SpellGraphCodec.encode(savedGraph)));
    }

    private void initializeEditors() {
        Map<Integer, GrimoireEditorSlot.Stored> recovered = Map.of();
        try {
            String world = null;
            if (minecraft.getSingleplayerServer() != null) {
                world = "single:" + minecraft.getSingleplayerServer().getWorldPath(LevelResource.ROOT)
                    .toAbsolutePath().normalize();
            } else if (minecraft.getCurrentServer() != null) {
                world = "server:" + minecraft.getCurrentServer().ip;
            }
            if (world != null && minecraft.player != null) {
                draftStore = new GrimoireDraftStore(GrimoireDraftStore.scopedPath(
                    minecraft.gameDirectory.toPath(), minecraft.player.getUUID(), world));
                recovered = draftStore.load();
                for (var entry : recovered.values()) SpellGraphCodec.decode(entry.draft().graph());
                lastJournal = recovered;
            } else journalWarning = "No stable world identity; drafts remain in this session.";
        } catch (IOException | SpellValidationException | RuntimeException e) {
            RealityUnfolded.LOGGER.warn("Unable to read local Grimoire drafts; keeping the prior journal untouched", e);
            journalWarning = "Local draft file unavailable; unsaved edits are session-only.";
            draftStore = null;
            recovered = Map.of();
        }
        for (int i = 0; i < GrimoireData.SLOT_COUNT; i++) {
            editors.add(new GrimoireEditorSlot(savedVersion(i), recovered.get(i)));
        }
        scheduleJournal();
    }

    private void loadSlot(int slot) {
        if (slot == editingSlot) return;
        finishCurrentEdit();
        flushDrafts();
        editingSlot = slot;
        loadEditingSlot();
        fitGraph();
        refreshSlotButtons();
        updateEditorControls();
    }

    private void loadEditingSlot() {
        restoreEditor(editor().current(), true);
        panX = 36; panY = 28; zoom = 1.0D;
        if (editor().conflict()) {
            status = "Recovered draft; server spell changed. Review before saving.";
            statusColor = 0xFFE4B06A;
        } else if (editor().dirty()) {
            status = "Unfinished local draft restored.";
            statusColor = MUTED;
        } else if (unreadableSlots.contains(editingSlot)) {
            status = "Saved instructions could not be opened. Replacing them requires saving.";
            statusColor = 0xFFFF7474;
        } else {
            status = editingSlot == selectedSlot ? "Editing the active spell." : "Editing spell " + (editingSlot + 1) + ".";
            statusColor = MUTED;
        }
    }

    private void restoreEditor(Draft draft, boolean resetSelection) {
        restoring = true;
        try {
            graph = SpellGraphCodec.decode(draft.graph());
            nameBox.setValue(draft.name());
        } catch (SpellValidationException exception) {
            // Journal input was already decoded on load and history only records encoded graphs.
            RealityUnfolded.LOGGER.error("Unable to restore Grimoire editor snapshot", exception);
            status = "Draft could not be restored safely.";
            statusColor = 0xFFFF7474;
        } finally {
            restoring = false;
        }
        if (resetSelection || graph.node(selectedNode) == null) selectedNode = -1;
        if (parameterBox != null && parameterBox.isFocused()) setFocused(null);
        parameterNode = -1;
        pendingWireNode = -1;
        pendingWirePort = null;
        wirePressed = false;
        wireDragged = false;
        draggingNode = -1;
        detailScroll = 0;
        updateInspectorControls();
    }

    private void captureEdit(boolean rename) {
        if (!initialized || restoring || nameBox == null) return;
        if (editor().record(currentDraft(), rename, System.nanoTime())) {
            scheduleJournal();
            refreshSlotButtons();
            updateEditorControls();
        }
    }

    private void finishCurrentEdit() {
        if (!initialized) return;
        captureEdit(false);
        editor().endGroup();
        draggingNode = -1;
    }

    private void scheduleJournal() {
        journalPending = true;
        journalDue = clientTicks + 10; // debounce rapid typing and slider/parameter changes
    }

    private void flushDrafts() {
        if (!journalPending) return;
        if (draftStore == null) { journalPending = false; return; }
        Map<Integer, GrimoireEditorSlot.Stored> entries = new HashMap<>();
        for (int i = 0; i < editors.size(); i++) {
            var entry = editors.get(i).stored();
            if (entry != null) entries.put(i, entry);
        }
        if (entries.equals(lastJournal)) {
            journalPending = false;
            return;
        }
        try {
            draftStore.save(entries);
            lastJournal = Map.copyOf(entries);
            journalPending = false;
            journalWarning = "";
        } catch (IOException | RuntimeException e) {
            journalPending = false; // retry on the next edit or close, not every frame
            journalWarning = "Local draft autosave failed; keep the book open or save on the server.";
            RealityUnfolded.LOGGER.warn("Unable to autosave local Grimoire drafts", e);
        }
    }

    @Override public void removed() {
        if (initialized) {
            commitParameterEntry();
            finishCurrentEdit();
            scheduleJournal();
            flushDrafts();
        }
        super.removed();
    }

    private void history(boolean redo) {
        cancelParameterEntry();
        finishCurrentEdit();
        if (!(redo ? editor().redo() : editor().undo())) return;
        restoreEditor(editor().current(), false);
        status = redo ? "Edit redone." : "Edit undone.";
        statusColor = MUTED;
        scheduleJournal();
        refreshSlotButtons();
        updateEditorControls();
    }

    private void revert() {
        cancelParameterEntry();
        finishCurrentEdit();
        if (!editor().revert(System.nanoTime())) return;
        restoreEditor(editor().current(), true);
        fitGraph();
        status = "Restored saved instructions. Undo to recover the draft.";
        statusColor = MUTED;
        scheduleJournal();
        refreshSlotButtons();
        updateEditorControls();
    }

    private void check() {
        if (!commitParameterEntry()) return;
        finishCurrentEdit();
        if (pending != null) return;
        Draft submitted = currentDraft();
        pending = new PendingRequest(editingSlot, submitted, true, clientTicks + 160);
        ModNetwork.checkGraph(editingSlot, submitted.graph());
        status = "Checking unsaved instructions on the server...";
        statusColor = MUTED;
        updateEditorControls();
    }

    private void save(boolean select) {
        if (!commitParameterEntry()) return;
        finishCurrentEdit();
        if (pending != null) return;
        // A recovered draft may predate a save from another client or session.
        if (editor().conflict() || unreadableSlots.contains(editingSlot)) {
            int slot = editingSlot;
            String revision = editor().saved().revision();
            minecraft.setScreen(new ConfirmScreen(confirmed -> {
                minecraft.setScreen(this);
                if (confirmed && editingSlot == slot && pending == null) submitSave(select, revision);
            }, Component.literal("Replace the server-saved spell?"),
                Component.literal("This local draft differs from the current server version. Replacing it is intentional; keeping the draft does not change the server."),
                Component.literal("Replace saved"), Component.literal("Keep editing")));
            return;
        }
        submitSave(select, editor().saved().revision());
    }

    private void submitSave(boolean select, String expectedRevision) {
        Draft raw = currentDraft();
        Draft submitted = new Draft(GrimoireData.normalizedName(editingSlot, raw.name()), raw.graph());
        if (!raw.equals(submitted)) {
            restoreEditor(submitted, false);
            captureEdit(false);
        }
        // Journal first, so closing the screen or a failed server validation cannot lose edits.
        scheduleJournal();
        flushDrafts();
        pending = new PendingRequest(editingSlot, submitted, false, clientTicks + 160);
        ModNetwork.saveGraph(editingSlot, submitted.name(), submitted.graph(), select, expectedRevision);
        status = "Saving graph instructions on the server...";
        statusColor = MUTED;
        updateEditorControls();
    }

    private void updateEditorControls() {
        if (!initialized || undoButton == null) return;
        undoButton.active = editor().canUndo() || draggingNode >= 0;
        redoButton.active = editor().canRedo();
        revertButton.active = editor().dirty();
        saveButton.active = pending == null;
        activateButton.active = pending == null;
        checkButton.active = pending == null;
    }

    private void setRoot() {
        if (graph.node(selectedNode) != null) graph.setRootId(selectedNode);
        captureEdit(false);
        updateInspectorControls();
    }

    private void adjustParameter(int direction) {
        if (!commitParameterEntry()) return;
        graph.adjustParameter(selectedNode, direction, hasShiftDown());
        captureEdit(false);
        updateInspectorControls();
    }

    private void deleteSelected() {
        if (selectedNode < 0) return;
        if (hasShiftDown()) {
            if (!GrimoireGraphTools.removeAndBridge(graph, selectedNode)) {
                status = "Cannot bridge this glyph. Normal Remove disconnects it.";
                statusColor = 0xFFE4B06A;
                return;
            }
            status = "Glyph removed; adjacent paths reconnected.";
        } else {
            graph.remove(selectedNode);
            status = "Glyph removed.";
        }
        statusColor = MUTED;
        selectedNode = -1;
        pendingWireNode = -1;
        captureEdit(false);
        updateInspectorControls();
    }

    private void duplicateSelected() {
        finishCurrentEdit();
        if (selectedNode < 0) return;
        var duplicate = GrimoireGraphTools.duplicate(graph, selectedNode);
        if (duplicate == null) {
            status = "Could not duplicate this glyph: graph limit reached.";
            statusColor = 0xFFE4B06A;
            return;
        }
        selectedNode = duplicate.id();
        pendingWireNode = -1;
        status = "Copied glyph. Select an output to connect it.";
        statusColor = MUTED;
        captureEdit(false);
        updateInspectorControls();
        centerOnIfHidden(duplicate);
    }

    private void arrangeGlyphs() {
        finishCurrentEdit();
        GrimoireGraphTools.arrange(graph);
        captureEdit(false);
        fitGraph();
        status = "Glyphs arranged; connections unchanged.";
        statusColor = MUTED;
    }

    private void centerOnIfHidden(SpellGraphDraft.Node node) {
        if (node != null && (zoom < 0.35 || !insideCanvas(worldToScreenX(node.x()), worldToScreenY(node.y()))
            || !insideCanvas(worldToScreenX(node.x() + NODE_WIDTH), worldToScreenY(node.y() + NODE_HEIGHT)))) {
            if (zoom < 0.35) zoom = 0.8;
            panX = layout.canvas().w()/2.0 - (node.x() + NODE_WIDTH/2.0)*zoom;
            panY = layout.canvas().h()/2.0 - (node.y() + NODE_HEIGHT/2.0)*zoom;
        }
    }

    private void cancelParameterEntry() {
        if (parameterBox != null && parameterBox.isFocused()) {
            setFocused(null);
            parameterNode = -1;
            updateInspectorControls();
        }
    }

    private boolean commitParameterEntry() {
        if (parameterBox == null || !parameterBox.isFocused() || !initialized) return true;
        var node = graph.node(parameterNode);
        boolean accepted = true;
        String input = parameterBox.getValue();
        setFocused(null);
        if (node != null) {
            try {
                var word = WordRegistry.presentation(node.word());
                int value = GrimoireParameterInput.parse(word, input);
                if (graph.setParameter(node.id(), value)) captureEdit(false);
            } catch (IllegalArgumentException exception) {
                status = exception.getMessage();
                statusColor = 0xFFFF7474;
                accepted = false;
            }
        }
        parameterNode = -1;
        updateInspectorControls();
        return accepted;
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
        if (parameterBox != null) parameterBox.visible = parameterized && layout.parameter().w() >= 48;
        if (parameterized) {
            var spec = WordRegistry.presentation(node.word()).parameter();
            int value = node.integerArgument();
            parameterMinusButton.active = value > spec.minimum();
            parameterPlusButton.active = value < spec.maximum();
            var hint = net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                WordRegistry.presentation(node.word()).parameterLabel(value) + (spec.step() > 1 ? " (Shift: fine adjustment)" : "")));
            parameterMinusButton.setTooltip(hint); parameterPlusButton.setTooltip(hint);
            if (parameterBox != null && (parameterNode != selectedNode || !parameterBox.isFocused())) {
                String valueText = GrimoireParameterInput.display(WordRegistry.presentation(node.word()), value);
                if (!parameterBox.getValue().equals(valueText)) parameterBox.setValue(valueText);
                parameterNode = selectedNode;
                parameterBox.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                    WordRegistry.presentation(node.word()).parameterLabel(value) + " - type a value and press Enter")));
            }
        } else parameterNode = -1;
    }

    public void acceptServerState(GrimoireStatePacket state) {
        if (!initialized) { applySnapshot(state); return; }
        commitParameterEntry();
        finishCurrentEdit();
        Draft visible = editor().current();
        var request = pending;
        applySnapshot(state);
        for (int i = 0; i < editors.size(); i++) {
            Draft acknowledged = state.valid() && request != null && !request.check() && request.slot() == i
                ? request.submitted() : null;
            editors.get(i).accept(savedVersion(i), acknowledged);
        }
        // Clean editors follow an external server change; dirty editors retain their working copy.
        if (!visible.equals(editor().current())) restoreEditor(editor().current(), true);
        if (request != null && !request.check()) pending = null;
        status = (request != null && request.slot() != editingSlot ? "Spell " + (request.slot()+1) + ": " : "") + state.message();
        statusColor = state.valid() ? 0xFF86D9B0 : 0xFFFF7474;
        scheduleJournal();
        flushDrafts();
        refreshSlotButtons();
        updateEditorControls();
    }

    public void acceptServerFeedback(String message, boolean valid, int ignoredManifestations) {
        var request = pending;
        pending = null;
        boolean earlier = request != null && (editingSlot != request.slot()
            || nameBox != null && !currentDraft().graph().equals(request.submitted().graph()));
        status = (earlier ? "Earlier draft: " : "") + message;
        statusColor = valid ? 0xFF86D9B0 : 0xFFFF7474;
        updateEditorControls();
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
            var local = initialized ? editors.get(i) : null;
            boolean dirty = local != null && local.dirty();
            String marker = local != null && local.conflict() ? "!" : dirty ? "+" : "";
            String prefix = (i == editingSlot ? ">" : "") + (i + 1) + (i == selectedSlot ? "*" : "") + marker;
            String name = local == null ? slots.get(i).name() : local.current().name();
            String label = b.getWidth() >= 75 ? prefix + " " + name : prefix;
            b.setMessage(Component.literal(trim(label, b.getWidth() - 4)));
            b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                name + (i == selectedSlot ? " (active)" : "") + (i == editingSlot ? " (editing)" : "")
                + (local != null && local.conflict() ? " - server changed" : dirty ? " - local draft" : ""))));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (parameterBox != null && parameterBox.isFocused()
            && !parameterBox.isMouseOver(mouseX, mouseY) && !commitParameterEntry()) return true;
        if (nameBox != null && !nameBox.isMouseOver(mouseX, mouseY)) editor().endGroup();
        if (draggingNode >= 0) finishCurrentEdit();
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (categoryPicker && layout.wordList().contains(mouseX, mouseY)) {
                int visible = (int)((mouseY-layout.wordList().y()) / PALETTE_ROW_HEIGHT);
                int index = categoryScroll + visible;
                var list = categories();
                if (visible < paletteVisibleRows() && index >= 0 && index < list.size()) {
                    selectedCategory = list.get(index);
                    paletteScroll = 0;
                    categoryPicker = false;
                    refreshCategoryButtons();
                }
                return true;
            }
            categoryPicker = false;
            refreshCategoryButtons();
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
                    wirePressed = true;
                    wireDragged = false;
                    wirePressX = mouseX; wirePressY = mouseY;
                    return true;
                }
                int input = inputNodeAt(mouseX, mouseY);
                int node = nodeAt(mouseX, mouseY);
                if (pendingWireNode >= 0 && (input >= 0 || node >= 0)) {
                    finishWire(input >= 0 ? input : node);
                    return true;
                }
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
                    captureEdit(false);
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
        if (wirePressed && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            wireDragged |= distanceSquared(mouseX, mouseY, wirePressX, wirePressY) > 16;
            return true;
        }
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
        if (wirePressed && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            wirePressed = false;
            boolean dragged = wireDragged || distanceSquared(mouseX, mouseY, wirePressX, wirePressY) > 16;
            wireDragged = false;
            if (dragged) {
                int target = insideCanvas(mouseX, mouseY) ? inputNodeAt(mouseX, mouseY) : -1;
                if (target < 0 && insideCanvas(mouseX, mouseY)) target = nodeAt(mouseX, mouseY);
                if (target >= 0) finishWire(target);
                else {
                    pendingWireNode = -1;
                    pendingWirePort = null;
                    status = "Connection cancelled.";
                    statusColor = MUTED;
                }
            }
            // A short click leaves the output selected for click-to-connect or Shift-click insert.
            return true;
        }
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
                centerOnIfHidden(graph.node(selectedNode));
            }
            paletteDrag = null;
            return true;
        }
        if (draggingNode >= 0 && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            captureEdit(false); // one history entry for the entire gesture
            draggingNode = -1;
        }
        panning = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void finishWire(int target) {
        boolean connected = pendingWireNode >= 0 && pendingWirePort != null
            && graph.connect(pendingWireNode, pendingWirePort, target);
        pendingWireNode = -1;
        pendingWirePort = null;
        status = connected ? "Glyphs connected." : "Cannot connect these glyphs.";
        statusColor = connected ? MUTED : 0xFFFF7474;
        captureEdit(false);
    }

    private void addGlyph(SpellWordPresentation word, int x, int y, boolean append) {
        int sourceId = pendingWireNode >= 0 ? pendingWireNode : selectedNode;
        var source = graph.node(sourceId);
        SpellPort port = pendingWireNode >= 0 ? pendingWirePort : null;
        if (append && source != null && port == null) {
            var outputs = WordRegistry.presentation(source.word()).outputs();
            if (outputs.size() == 1) {
                var next = outputs.get(0);
                if (hasShiftDown() || graph.edges().stream().noneMatch(e -> e.from() == sourceId && e.port() == next)) port = next;
            }
        }
        if (append && hasShiftDown()) {
            if (source == null || port == null) {
                status = "Choose the connected output where the glyph should go.";
                statusColor = 0xFFE4B06A;
                return;
            }
            var result = GrimoireGraphTools.insert(graph, sourceId, port, word.id(), x, y);
            if (!result.success()) {
                status = result.error();
                statusColor = 0xFFE4B06A;
                return;
            }
            selectedNode = result.node().id();
            pendingWireNode = -1;
            detailScroll = 0;
            status = "Glyph inserted; existing destination kept.";
            statusColor = MUTED;
            captureEdit(false);
            updateInspectorControls();
            return;
        }
        if (append) {
            var free = GrimoireGraphTools.openPosition(graph, x, y);
            x = free.x(); y = free.y();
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
        captureEdit(false);
        updateInspectorControls();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (layout.wordList().contains(mouseX, mouseY)) {
            if (categoryPicker) {
                categoryScroll = Math.max(0, Math.min(Math.max(0, categories().size()-paletteVisibleRows()),
                    categoryScroll - (int)Math.signum(delta)));
                return true;
            }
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
        if (parameterBox != null && parameterBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                commitParameterEntry(); return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || hasControlDown() && keyCode == GLFW.GLFW_KEY_Z) {
                cancelParameterEntry(); return true;
            }
        }
        if (hasControlDown() && !searchBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_Z || keyCode == GLFW.GLFW_KEY_Y) {
                history(keyCode == GLFW.GLFW_KEY_Y || hasShiftDown());
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_S) { save(false); return true; }
            if (!nameBox.isFocused() && (parameterBox == null || !parameterBox.isFocused())) {
                if (keyCode == GLFW.GLFW_KEY_D) { duplicateSelected(); return true; }
                if (keyCode == GLFW.GLFW_KEY_L) { arrangeGlyphs(); return true; }
            }
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && categoryPicker) {
            categoryPicker = false; refreshCategoryButtons(); return true;
        }
        if ((keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE)
            && !searchBox.isFocused() && !nameBox.isFocused()
            && (parameterBox == null || !parameterBox.isFocused())) {
            deleteSelected();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && pendingWireNode >= 0) {
            pendingWireNode = -1;
            pendingWirePort = null;
            wirePressed = false;
            wireDragged = false;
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
        updateEditorControls();
        super.render(graphics, mouseX, mouseY, partialTick);
        // A single short help line when hovering; description is available in Details after placement.
        var hover = paletteWordAt(mouseX, mouseY);
        if (hover != null && paletteDrag == null) {
            graphics.renderTooltip(font, font.split(Component.literal(
                hover.displayName() + " - click to add, Shift-click to insert, drag to place"),
                Math.max(1, Math.min(220,width-24))), mouseX, mouseY);
        } else if (layout.status().contains(mouseX, mouseY)) {
            String fullStatus = (editor().conflict() ? "A newer server spell exists. " : "")
                + (editor().dirty() ? "Unsaved draft. " : "") + status
                + (journalWarning.isEmpty() ? "" : " " + journalWarning);
            graphics.renderTooltip(font, font.split(Component.literal(fullStatus), Math.max(1, Math.min(width - 24, 240))), mouseX, mouseY);
        } else if (insideCanvas(mouseX, mouseY) && paletteDrag == null && draggingNode < 0 && !panning && pendingWireNode < 0) {
            var port = outputPortAt(mouseX, mouseY);
            if (port != null) {
                String path = port.port() == SpellPort.TRUE ? "True path" : port.port() == SpellPort.FALSE ? "False path" : "Next glyph";
                graphics.renderTooltip(font, Component.literal(trim(path + " - click or drag to link; right-click to unlink", width-24)), mouseX, mouseY);
            } else if (selectedNode >= 0 && nodeAt(mouseX, mouseY) == selectedNode) {
                graphics.renderTooltip(font, Component.literal("Ctrl+D: duplicate | Shift+Delete: bridge"), mouseX, mouseY);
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
        // A restrained point constellation, not an engineering grid. Limit work on huge framebuffers.
        step = Math.max(28, Math.max(step, Math.max(c.w(), c.h()) / 25));
        int x0 = c.x() + Math.floorMod((int)panX, step);
        int y0 = c.y() + Math.floorMod((int)panY, step);
        for (int x = x0; x < c.right(); x += step)
            for (int y = y0; y < c.bottom(); y += step)
                g.fill(x, y, x+1, y+1, 0x70564471);
    }

    private void drawPalette(GuiGraphics g, int mouseX, int mouseY) {
        var r = layout.wordList();
        if (categoryPicker) {
            var categories = categories();
            categoryScroll = Math.max(0, Math.min(categoryScroll, categories.size()-paletteVisibleRows()));
            for (int visible = 0; visible < paletteVisibleRows() && categoryScroll+visible < categories.size(); visible++) {
                String value = categories.get(categoryScroll+visible);
                int y = r.y() + visible*PALETTE_ROW_HEIGHT;
                boolean hovered = r.contains(mouseX, mouseY) && mouseY >= y && mouseY < y+PALETTE_ROW_HEIGHT;
                g.fill(r.x(), y, r.right()-5, y+PALETTE_ROW_HEIGHT-1, hovered ? 0xFF513368 : 0xFF2B2038);
                g.drawString(font, trim((value.equals(selectedCategory) ? "> " : "") + displayCategory(value), r.w()-12),
                    r.x()+4, y+5, value.equals(selectedCategory) ? GOLD : TEXT, false);
            }
            return;
        }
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
        double lead = Math.max(3, Math.min(scaled(88), Math.abs(x2-x1)*0.5 + Math.abs(y2-y1)*0.2));
        double previousX = x1, previousY = y1;
        int segments = Math.max(4, Math.min(14, (Math.abs(x2-x1)+Math.abs(y2-y1))/14));
        for (int i = 1; i <= segments; i++) {
            double t = i/(double)segments, u = 1-t;
            double x = u*u*u*x1 + 3*u*u*t*(x1+lead) + 3*u*t*t*(x2-lead) + t*t*t*x2;
            double y = u*u*u*y1 + 3*u*u*t*y1 + 3*u*t*t*y2 + t*t*t*y2;
            drawThreadSegment(graphics, previousX, previousY, x, y, color);
            previousX = x; previousY = y;
        }
    }

    private void drawThreadSegment(GuiGraphics g, double x1, double y1, double x2, double y2, int color) {
        double dx = x2-x1, dy = y2-y1, length = Math.hypot(dx,dy);
        if (length < 0.1) return;
        g.pose().pushPose();
        g.pose().translate(x1, y1, 0);
        g.pose().mulPose(Axis.ZP.rotation((float)Math.atan2(dy,dx)));
        g.fill(0,-1,(int)Math.ceil(length)+1,1,color);
        g.pose().popPose();
    }

    private void drawNodes(GuiGraphics graphics, int mouseX, int mouseY) {
        for (SpellGraphDraft.Node node : graph.nodes()) {
            int x = worldToScreenX(node.x());
            int y = worldToScreenY(node.y());
            int w = scaled(NODE_WIDTH);
            int h = scaled(NODE_HEIGHT);
            int border = node.id() == graph.rootId() ? GOLD : node.id() == selectedNode ? VIOLET : 0xFF756188;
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
            boolean hasDetail = node.legacyTargeting() || presentation.hasPlayerParameter() || node.id() == graph.rootId();
            if (h >= 13 && w >= 22) graphics.drawString(font, trim(glyphLabel, w-14), x+7, y+Math.max(2, (h-8)/2-(h>=31 && hasDetail ? 6 : 0)), TEXT, false);
            if (h >= 31 && w >= 60) {
                String detail = node.legacyTargeting() ? "Legacy targeting"
                    : presentation.hasPlayerParameter() ? presentation.parameterLabel(node.integerArgument())
                    : node.id() == graph.rootId() ? "Spell start" : "";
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
        var node = graph.node(selectedNode);
        int parameterLine = node != null && WordRegistry.presentation(node.word()).hasPlayerParameter() ? 12 : 0;
        return Math.max(0, detailLines().size()*10 + 25 + parameterLine - layout.inspectorText().h());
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
            if (word.hasPlayerParameter()) {
                g.drawString(font, trim(word.parameterLabel(node.integerArgument()), r.w()-6), r.x()+3, y, VIOLET, false);
                y += 12;
            }
            for (var line : detailLines()) {
                g.drawString(font, line, r.x()+3, y, TEXT, false);
                y += 10;
            }
            if (node.id() == graph.rootId()) g.drawString(font, "Spell start", r.x()+3, y, GOLD, false);
        }
        g.disableScissor();
    }

    private void drawFooter(GuiGraphics g) {
        var r = layout.status();
        if (!r.visible()) return;
        // The quote remains informational; authoritative validation happens on save/cast.
        if (summaryGraph != graph || summaryRevision != graph.semanticRevision() || summary == null) {
            summaryGraph = graph;
            summaryRevision = graph.semanticRevision();
            summary = SpellGraphAnalysis.summarize(graph);
        }
        String mana = summary.informationalManaCost() < 0 ? "Entry: --" : "Entry: " + summary.informationalManaCost() + (summary.laterCosts() ? "+" : "") + " mana";
        String loose = summary.disconnectedNodes() > 0 ? " | " + summary.disconnectedNodes() + " loose" : "";
        String dirty = editor().conflict() ? "Conflict | " : editor().dirty()
            ? (journalWarning.isEmpty() ? "Draft | " : "Draft (local!) | ") : "";
        String warning = journalWarning.isEmpty() ? "" : " | Draft storage!";
        String line = dirty + mana + loose + warning + "  |  " + status;
        g.enableScissor(r.x(), r.y(), r.right(), r.bottom());
        g.drawString(font, trim(line, r.w()-2), r.x(), r.y()+Math.max(0,(r.h()-8)/2), statusColor, false);
        g.disableScissor();
    }

    private SpellWordPresentation paletteWordAt(double mouseX, double mouseY) {
        if (categoryPicker || !layout.wordList().contains(mouseX, mouseY)) return null;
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


