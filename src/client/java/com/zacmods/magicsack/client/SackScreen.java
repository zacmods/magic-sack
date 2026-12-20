package com.zacmods.magicsack.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import com.zacmods.magicsack.SackMenu;
import com.zacmods.magicsack.SackStorage;
import com.zacmods.magicsack.network.SackActionPayload;

/**
 * Your inventory on the left, the sack on the right: a scrollable, searchable grid of
 * everything stored, with a count on each item.
 */
public class SackScreen extends AbstractContainerScreen<SackMenu> {
	// Overall size
	private static final int WIDTH = 372;
	private static final int HEIGHT = 176;
	private static final int INV_PANEL_W = 176;

	// Sack panel (right side)
	private static final int PANEL_X = 180;
	private static final int COLS = 9;
	private static final int ROWS = 8;
	private static final int GRID_X = PANEL_X + 8;
	private static final int GRID_Y = 22;
	private static final int SEARCH_W = 144;
	private static final int SCROLL_X = GRID_X + COLS * 18 + 4;
	private static final int SCROLL_W = 10;
	private static final int TRACK_H = ROWS * 18;

	// Mouse buttons. Minecraft 26.1 and 26.2 still use GLFW numbering: 0 = left, 1 = right, 2 = middle.
	// (26.3 switched to SDL, where 1 = left and 3 = right, so this differs between branches.)
	private static final int MOUSE_LEFT = GLFW.GLFW_MOUSE_BUTTON_LEFT;
	private static final int MOUSE_RIGHT = GLFW.GLFW_MOUSE_BUTTON_RIGHT;

	// Colours
	private static final int INV_BG = 0xFFC6C6C6;
	private static final int INV_LIGHT = 0xFFFFFFFF;
	private static final int INV_DARK = 0xFF555555;
	private static final int SACK_BG = 0xFF2B1A40;
	private static final int SACK_LIGHT = 0xFF6B4A9A;
	private static final int SACK_DARK = 0xFF140B20;
	private static final int SACK_SLOT = 0xFF3D2A57;
	private static final int SACK_SLOT_DARK = 0xFF1A1026;
	private static final int SACK_SLOT_LIGHT = 0xFF7A5AA8;
	private static final int SACK_TEXT = 0xFFD9C8F5;
	private static final int SACK_TEXT_DIM = 0xFF8E7BB0;

	private EditBox search;
	private Button sortButton;
	private boolean sortByName = false;

	private List<SackMenu.ClientEntry> view = new ArrayList<>();
	private int lastVersion = -1;
	private String lastQuery = "";
	private int scrollRow = 0;
	private boolean draggingScroll = false;
	private boolean consumedClick = false;
	private SackMenu.ClientEntry hovered = null;

	public SackScreen(SackMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
	}

	@Override
	protected void init() {
		String previousSearch = search != null ? search.getValue() : "";
		super.init();

		titleLabelX = 8;
		titleLabelY = 6;
		inventoryLabelX = 8;
		inventoryLabelY = SackMenu.INV_Y - 11;

		search = new EditBox(font, leftPos + GRID_X + 3, topPos + 7, SEARCH_W - 6, 10, Component.translatable("gui.magicsack.search"));
		search.setBordered(false);
		search.setMaxLength(64);
		search.setTextColor(0xFFFFFFFF);
		search.setValue(previousSearch);
		addRenderableWidget(search);

		sortButton = addRenderableWidget(Button.builder(sortLabel(), b -> {
					sortByName = !sortByName;
					b.setMessage(sortLabel());
					lastVersion = -1;
				})
				.pos(leftPos + GRID_X + SEARCH_W + 2, topPos + 4)
				.size(16, 14)
				.tooltip(Tooltip.create(Component.translatable("gui.magicsack.sort.tooltip")))
				.build());

		addRenderableWidget(Button.builder(Component.translatable("gui.magicsack.deposit_all"), b -> send(SackMenu.ACTION_DEPOSIT_INVENTORY, -1))
				.pos(leftPos + 8, topPos + 58)
				.size(INV_PANEL_W - 16, 18)
				.tooltip(Tooltip.create(Component.translatable("gui.magicsack.deposit_all.tooltip")))
				.build());

		lastVersion = -1;
	}

	private Component sortLabel() {
		return Component.literal(sortByName ? "A" : "#");
	}

	private void send(int action, int entryId) {
		ClientPacketDistributor.sendToServer(new SackActionPayload(action, entryId));
	}

	// ---- List building ----

	private void refreshView() {
		String query = search.getValue().trim().toLowerCase(Locale.ROOT);
		if (menu.clientVersion == lastVersion && query.equals(lastQuery)) {
			return;
		}
		boolean queryChanged = !query.equals(lastQuery);
		lastVersion = menu.clientVersion;
		lastQuery = query;

		List<SackMenu.ClientEntry> list = new ArrayList<>();
		for (SackMenu.ClientEntry entry : menu.clientEntries.values()) {
			if (query.isEmpty() || matches(entry, query)) {
				list.add(entry);
			}
		}

		Comparator<SackMenu.ClientEntry> byName = Comparator.comparing(e -> e.stack.getHoverName().getString().toLowerCase(Locale.ROOT));
		if (sortByName) {
			list.sort(byName);
		} else {
			list.sort(Comparator.<SackMenu.ClientEntry>comparingLong(e -> e.count).reversed().thenComparing(byName));
		}

		view = list;
		if (queryChanged) {
			scrollRow = 0;
		}
		clampScroll();
	}

	private static boolean matches(SackMenu.ClientEntry entry, String query) {
		if (entry.stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)) {
			return true;
		}
		return BuiltInRegistries.ITEM.getKey(entry.stack.getItem()).toString().contains(query);
	}

	private int totalRows() {
		return (view.size() + COLS - 1) / COLS;
	}

	private int maxScroll() {
		return Math.max(0, totalRows() - ROWS);
	}

	private void clampScroll() {
		scrollRow = Math.max(0, Math.min(scrollRow, maxScroll()));
	}

	@Override
	public void containerTick() {
		super.containerTick();
		refreshView();
	}

	// ---- Drawing ----

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		refreshView();

		int x = leftPos;
		int y = topPos;

		// Left: inventory panel, vanilla style
		drawPanel(g, x, y, INV_PANEL_W, HEIGHT, INV_BG, INV_LIGHT, INV_DARK);
		for (Slot slot : menu.slots) {
			drawSlotBg(g, x + slot.x - 1, y + slot.y - 1, 0xFF8B8B8B, 0xFF373737, 0xFFFFFFFF);
		}
		drawStats(g, x, y);

		// Right: the sack
		drawPanel(g, x + PANEL_X, y, WIDTH - PANEL_X, HEIGHT, SACK_BG, SACK_LIGHT, SACK_DARK);

		// Search box
		g.fill(x + GRID_X, y + 5, x + GRID_X + SEARCH_W, y + 18, 0xFF000000);
		g.fill(x + GRID_X + 1, y + 6, x + GRID_X + SEARCH_W - 1, y + 17, 0xFF1A1026);
		if (search.getValue().isEmpty() && !search.isFocused()) {
			g.text(font, I18n.get("gui.magicsack.search"), x + GRID_X + 3, y + 7, SACK_TEXT_DIM, false);
		}

		// Grid
		hovered = null;
		int start = scrollRow * COLS;
		for (int row = 0; row < ROWS; row++) {
			for (int col = 0; col < COLS; col++) {
				int cx = x + GRID_X + col * 18;
				int cy = y + GRID_Y + row * 18;
				drawSlotBg(g, cx, cy, SACK_SLOT, SACK_SLOT_DARK, SACK_SLOT_LIGHT);

				int index = start + row * COLS + col;
				SackMenu.ClientEntry entry = index < view.size() ? view.get(index) : null;
				if (entry != null) {
					g.item(entry.stack, cx + 1, cy + 1);
					g.itemDecorations(font, entry.stack, cx + 1, cy + 1);
					drawCount(g, entry.count, cx + 1, cy + 1);
				}

				if (mouseX >= cx + 1 && mouseX < cx + 17 && mouseY >= cy + 1 && mouseY < cy + 17) {
					g.fill(cx + 1, cy + 1, cx + 17, cy + 17, 0x80FFFFFF);
					hovered = entry;
				}
			}
		}

		if (view.isEmpty()) {
			String message = I18n.get(menu.clientEntries.isEmpty() ? "gui.magicsack.empty" : "gui.magicsack.no_matches");
			int tx = x + GRID_X + (COLS * 18 - font.width(message)) / 2;
			int ty = y + GRID_Y + TRACK_H / 2 - 4;
			g.text(font, message, tx, ty, SACK_TEXT, true);
		}

		// Scrollbar
		int sx = x + SCROLL_X;
		int sy = y + GRID_Y;
		g.fill(sx, sy, sx + SCROLL_W, sy + TRACK_H, SACK_SLOT_DARK);
		int thumbH = thumbHeight();
		int thumbY = sy + thumbOffset(thumbH);
		int thumbColor = maxScroll() > 0 ? 0xFFB48CE6 : 0xFF4E3A6B;
		g.fill(sx + 1, thumbY, sx + SCROLL_W - 1, thumbY + thumbH, thumbColor);
	}

	private void drawStats(GuiGraphicsExtractor g, int x, int y) {
		long totalItems = 0;
		for (SackMenu.ClientEntry entry : menu.clientEntries.values()) {
			totalItems += entry.count;
			if (totalItems < 0) {
				totalItems = Long.MAX_VALUE;
				break;
			}
		}
		int textColor = 0xFF404040;
		g.text(font, I18n.get("gui.magicsack.items", full(totalItems)), x + 8, y + 18, textColor, false);
		g.text(font, I18n.get("gui.magicsack.kinds", full(menu.clientEntries.size())), x + 8, y + 28, textColor, false);

		if (menu.clientCapacity < 0) {
			g.text(font, I18n.get("gui.magicsack.bottomless"), x + 8, y + 38, 0xFF7A2FC2, false);
		} else if (isOverLimit()) {
			// More is stored than this sack allows (a new sack without Bottomless, for example).
			// Taking out still works; putting in waits until it's back under the limit.
			g.text(font, I18n.get("gui.magicsack.over_limit", compact(menu.clientUsed), full(menu.clientCapacity)), x + 8, y + 38, 0xFFB02020, false);
			int barX = x + 8;
			int barY = y + 49;
			g.fill(barX, barY, barX + INV_PANEL_W - 16, barY + 4, 0xFFC23B3B);
		} else {
			long used = menu.clientUsed;
			g.text(font, I18n.get("gui.magicsack.space", full(used), full(menu.clientCapacity)), x + 8, y + 38, textColor, false);
			int barX = x + 8;
			int barY = y + 49;
			int barW = INV_PANEL_W - 16;
			g.fill(barX, barY, barX + barW, barY + 4, 0xFF555555);
			int filled = menu.clientCapacity == 0 ? barW : (int) (barW * used / menu.clientCapacity);
			int barColor = used >= menu.clientCapacity ? 0xFFC23B3B : 0xFF8A4FD1;
			g.fill(barX, barY, barX + filled, barY + 4, barColor);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);

		if (hovered != null && menu.getCarried().isEmpty() && minecraft != null && minecraft.player != null) {
			TooltipFlag flag = minecraft.options.advancedItemTooltips ? TooltipFlag.Default.ADVANCED : TooltipFlag.Default.NORMAL;
			List<Component> lines = new ArrayList<>(hovered.stack.getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, flag));
			lines.add(Component.translatable("gui.magicsack.stored", full(hovered.count)).withColor(0xB98CFF));
			if (menu.clientCapacity >= 0) {
				// Shows why a tool or a full shulker box takes up so much of a limited sack.
				long weight = SackStorage.unitWeight(hovered.stack);
				if (weight > 1) {
					lines.add(Component.translatable("gui.magicsack.weight", full(weight)).withColor(0x8E7BB0));
				}
			}
			g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
		} else if (isOverLimit() && menu.getCarried().isEmpty()
				&& mouseX >= leftPos + 8 && mouseX < leftPos + INV_PANEL_W - 8 && mouseY >= topPos + 37 && mouseY < topPos + 54) {
			g.setComponentTooltipForNextFrame(font, List.of(
					Component.translatable("gui.magicsack.over_limit.tooltip.1"),
					Component.translatable("gui.magicsack.over_limit.tooltip.2").withColor(0xA0A0A0),
					Component.translatable("gui.magicsack.over_limit.tooltip.3").withColor(0xA0A0A0),
					Component.translatable("gui.magicsack.over_limit.tooltip.4").withColor(0xA0A0A0)), mouseX, mouseY);
		}
	}

	private boolean isOverLimit() {
		return menu.clientCapacity >= 0 && menu.clientUsed > menu.clientCapacity;
	}

	private static void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, int bg, int light, int dark) {
		g.fill(x, y, x + w, y + h, 0xFF000000);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, dark);
		g.fill(x + 1, y + 1, x + w - 3, y + h - 3, light);
		g.fill(x + 3, y + 3, x + w - 3, y + h - 3, bg);
	}

	/** An 18x18 slot: dark top/left edge, light bottom/right edge. */
	private static void drawSlotBg(GuiGraphicsExtractor g, int x, int y, int fill, int dark, int light) {
		g.fill(x, y, x + 18, y + 18, light);
		g.fill(x, y, x + 17, y + 17, dark);
		g.fill(x + 1, y + 1, x + 17, y + 17, fill);
	}

	private void drawCount(GuiGraphicsExtractor g, long count, int ix, int iy) {
		if (count <= 1) {
			return;
		}
		String text = compact(count);
		int w = font.width(text);
		if (w <= 16) {
			g.text(font, text, ix + 17 - w, iy + 9, 0xFFFFFFFF, true);
		} else {
			float scale = 0.6f;
			g.pose().pushMatrix();
			g.pose().scale(scale, scale);
			int tx = (int) ((ix + 16 - w * scale) / scale);
			int ty = (int) ((iy + 16 - 7 * scale) / scale);
			g.text(font, text, tx, ty, 0xFFFFFFFF, true);
			g.pose().popMatrix();
		}
	}

	private int thumbHeight() {
		int rows = Math.max(ROWS, totalRows());
		return Math.max(12, TRACK_H * ROWS / rows);
	}

	private int thumbOffset(int thumbH) {
		int max = maxScroll();
		return max == 0 ? 0 : (TRACK_H - thumbH) * scrollRow / max;
	}

	// ---- Input ----

	private boolean inGrid(double mx, double my) {
		return mx >= leftPos + GRID_X && mx < leftPos + GRID_X + COLS * 18
				&& my >= topPos + GRID_Y && my < topPos + GRID_Y + TRACK_H;
	}

	private boolean inScrollbar(double mx, double my) {
		return mx >= leftPos + SCROLL_X && mx < leftPos + SCROLL_X + SCROLL_W
				&& my >= topPos + GRID_Y && my < topPos + GRID_Y + TRACK_H;
	}

	private boolean inSackPanel(double mx, double my) {
		return mx >= leftPos + PANEL_X && mx < leftPos + WIDTH && my >= topPos && my < topPos + HEIGHT;
	}

	private boolean inSearch(double mx, double my) {
		return mx >= leftPos + GRID_X && mx < leftPos + GRID_X + SEARCH_W && my >= topPos + 5 && my < topPos + 18;
	}

	private SackMenu.ClientEntry entryAt(double mx, double my) {
		int col = (int) ((mx - (leftPos + GRID_X)) / 18);
		int row = (int) ((my - (topPos + GRID_Y)) / 18);
		if (col < 0 || col >= COLS || row < 0 || row >= ROWS) {
			return null;
		}
		int index = (scrollRow + row) * COLS + col;
		return index < view.size() ? view.get(index) : null;
	}

	private void scrollToMouse(double my) {
		int thumbH = thumbHeight();
		double rel = (my - (topPos + GRID_Y) - thumbH / 2.0) / Math.max(1, TRACK_H - thumbH);
		scrollRow = (int) Math.round(Math.max(0, Math.min(1, rel)) * maxScroll());
		clampScroll();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		int button = event.button();

		if (inGrid(mx, my)) {
			if (getFocused() == search) {
				setFocused(null);
			}
			boolean carrying = !menu.getCarried().isEmpty();
			if (carrying) {
				if (button == MOUSE_LEFT) {
					send(SackMenu.ACTION_DEPOSIT_CARRIED, -1);
				} else if (button == MOUSE_RIGHT) {
					send(SackMenu.ACTION_DEPOSIT_ONE, -1);
				}
			} else {
				SackMenu.ClientEntry entry = entryAt(mx, my);
				if (entry != null) {
					if (button == MOUSE_LEFT) {
						send(event.hasShiftDown() ? SackMenu.ACTION_TAKE_TO_INVENTORY : SackMenu.ACTION_TAKE_STACK, entry.id);
					} else if (button == MOUSE_RIGHT) {
						send(SackMenu.ACTION_TAKE_HALF, entry.id);
					}
				}
			}
			consumedClick = true;
			return true;
		}

		if (inScrollbar(mx, my)) {
			draggingScroll = maxScroll() > 0;
			if (draggingScroll) {
				scrollToMouse(my);
			}
			consumedClick = true;
			return true;
		}

		if (button == MOUSE_RIGHT && inSearch(mx, my)) {
			search.setValue("");
			return true;
		}

		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (draggingScroll) {
			scrollToMouse(event.y());
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (draggingScroll || consumedClick) {
			draggingScroll = false;
			consumedClick = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (inSackPanel(mouseX, mouseY)) {
			if (scrollY > 0) {
				scrollRow--;
			} else if (scrollY < 0) {
				scrollRow++;
			}
			clampScroll();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// While typing a search, keys (like E) go to the box instead of closing the screen.
		if (search.isFocused() && !event.isEscape()) {
			if (search.keyPressed(event) || search.canConsumeInput()) {
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (search.charTyped(event)) {
			return true;
		}
		return super.charTyped(event);
	}

	// ---- Number formatting ----

	private static String full(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	/** 950, 1.2k, 34k, 5.6M ... short enough to fit on a slot. */
	static String compact(long n) {
		if (n < 1000) {
			return Long.toString(n);
		}
		String[] units = {"k", "M", "B", "T", "Q", "E"};
		double value = n;
		int unit = -1;
		while (value >= 1000 && unit < units.length - 1) {
			value /= 1000;
			unit++;
		}
		String format = value >= 10 ? "%.0f%s" : "%.1f%s";
		return String.format(Locale.ROOT, format, value, units[unit]);
	}
}
