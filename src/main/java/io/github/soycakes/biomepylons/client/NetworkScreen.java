package io.github.soycakes.biomepylons.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.navigation.CommonInputs;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import io.github.soycakes.biomepylons.BiomePylons;
import io.github.soycakes.biomepylons.Packets;
import io.github.soycakes.biomepylons.PylonItem;
import org.apache.commons.lang3.text.WordUtils;

import java.util.ArrayList;
import java.util.List;

/** The other pylons. Click one to go there. */
class NetworkScreen extends PanelScreen {

    private static final ResourceLocation WELL = BiomePylons.id("well");
    private static final int ROW = 22, ROWS = 9;

    private final List<Packets.Row> rows;

    NetworkScreen(Packets.OpenNetwork packet) {
        super(Component.translatable("gui.biomepylons.network"), packet.pylon(), 206, 32 + ROWS * ROW);
        rows = packet.rows();
    }

    @Override
    protected void init() {
        super.init();
        if (!rows.isEmpty()) addRenderableWidget(new PylonList());
    }

    /** The inventory key closes it too, like any vanilla container. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (super.keyPressed(key, scan, modifiers)) return true;
        if (!minecraft.options.keyInventory.matches(key, scan)) return false;
        onClose();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        g.blitSprite(WELL, left + 7, top + 19, panelWidth - 14, ROWS * ROW + 5);
        if (rows.isEmpty()) {
            Component none = Component.translatable("gui.biomepylons.empty");
            g.drawString(font, none, left + (panelWidth - font.width(none)) / 2, top + 17 + ROWS * ROW / 2, INK, false);
        }
    }

    private class PylonList extends ObjectSelectionList<PylonEntry> {

        PylonList() {
            super(NetworkScreen.this.minecraft, panelWidth - 16, ROWS * ROW + 3, top + 20, ROW);
            setX(left + 8);
            headerHeight = -3; // takes back most of the gap vanilla leaves above the first row
            rows.forEach(row -> addEntry(new PylonEntry(row)));
        }

        // Rows start at the left edge, without the gaps vanilla leaves for its full-screen lists.
        @Override
        public int getRowLeft() {
            return getX() + 1;
        }

        @Override
        public int getRowWidth() {
            return getWidth() - 2;
        }

        @Override
        protected int getScrollbarPosition() {
            return getRight() - SCROLLBAR_WIDTH;
        }

        boolean scrolls() {
            return scrollbarVisible();
        }

        boolean overScrollbar(double x) {
            return scrolls() && x >= getScrollbarPosition();
        }

        @Override
        protected void renderListBackground(GuiGraphics g) {}

        @Override
        protected void renderListSeparators(GuiGraphics g) {}

        @Override
        protected void renderSelection(GuiGraphics g, int top, int width, int height, int outer, int inner) {}
    }

    private class PylonEntry extends ObjectSelectionList.Entry<PylonEntry> {

        private final Packets.Row row;
        private final ItemStack icon;
        private final Component name, distance;

        PylonEntry(Packets.Row row) {
            this.row = row;
            icon = PylonItem.of(row.type());
            name = row.name().<Component>map(Component::literal).orElseGet(() -> BiomePylons.name(row.type()));
            distance = distance();
        }

        private Component distance() {
            if (!row.works()) return Component.translatable("gui.biomepylons.dormant");
            ResourceLocation there = row.pos().dimension().location();
            if (!there.equals(minecraft.level.dimension().location()))
                return Component.translatableWithFallback(there.toLanguageKey("dimension"),
                        WordUtils.capitalize(there.getPath().replace('_', ' ')));
            BlockPos to = row.pos().pos();
            int blocks = (int) Math.round(Math.sqrt(to.distSqr(pylon)));
            return Component.translatable(blocks == 1 ? "gui.biomepylons.block" : "gui.biomepylons.blocks", String.format("%,d", blocks));
        }

        @Override
        public Component getNarration() {
            return Component.translatable("narrator.select", Component.empty().append(name).append(", ").append(distance));
        }

        @Override
        public void render(GuiGraphics g, int index, int y, int x, int width, int height, int mouseX, int mouseY, boolean hovered,
                           float partialTick) {
            PylonList list = (PylonList) this.list;
            boolean blocked = row.blocked().isPresent();
            int right = x + width - (list.scrolls() ? 7 : 0);
            g.fill(x, y, right, y + ROW - 1, blocked ? 0xFF969696 : hovered || isFocused() ? 0xFF8892C9 : 0xFFB0B0B0);
            g.renderFakeItem(icon, x + 3, y + 2);

            int end = right - 4 - font.width(distance);
            g.drawString(font, distance, end, y + 7, blocked ? 0xFF823232 : 0xFF4B4B4B, false);
            line(g, name, x + 23, y + (row.name().isPresent() ? 2 : 7), end, blocked ? 0xFF505050 : 0xFF282828);
            if (row.name().isPresent()) line(g, BiomePylons.name(row.type()), x + 23, y + 12, end, 0xFF5F5F5F);

            if (hovered) {
                List<Component> lines = new ArrayList<>();
                lines.add(name);
                lines.add(Component.literal(row.pos().pos().toShortString()).withStyle(ChatFormatting.GRAY));
                row.blocked().ifPresent(why -> lines.add(why.copy().withStyle(ChatFormatting.RED)));
                setTooltipForNextRenderPass(lines.stream().map(Component::getVisualOrderText).toList());
            }
        }

        private void line(GuiGraphics g, Component text, int x, int y, int end, int color) {
            int room = end - 4 - x;
            String full = text.getString();
            g.drawString(font, font.width(full) <= room ? full : font.plainSubstrByWidth(full, room - font.width("...")) + "...", x, y,
                    color, false);
        }

        private boolean go() {
            if (row.blocked().isPresent()) return false;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            PacketDistributor.sendToServer(new Packets.Go(pylon, row.pos()));
            onClose();
            return true;
        }

        @Override
        public boolean mouseClicked(double x, double y, int button) {
            return !((PylonList) list).overScrollbar(x) && go();
        }

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            return CommonInputs.selected(key) && go();
        }
    }
}
