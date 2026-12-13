package de.texturemixer.gui;

import de.texturemixer.Category;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Startmenü: Auswahlrad mit großen Symbolen, die Mitte ist ausgewählt. */
public class WheelScreen extends Screen {
    private final Screen parent;
    private final List<Integer> tabs = MixerScreen.barTabs();
    private final Map<Integer, ItemStack> icons = new HashMap<>();
    private int target;       // gewählter Platz, läuft endlos weiter (Rad)
    private float pos;        // angezeigte Position, gleitet zum Ziel
    private float open;       // Einblend-Animation
    private long last;
    private double scrolled;
    private boolean first = true;

    public WheelScreen(Screen parent) {
        super(Component.literal("Pikachu Mod"));
        this.parent = parent;
        for (int i : tabs) icons.put(i, MixerScreen.makeIcon(Category.ALL.get(i)));
    }

    @Override
    protected void init() {
        int slot = MixerScreen.barSlot(MixerScreen.lastTab);
        if (first) {
            target = slot;
            pos = slot;
            first = false;
        } else if (Math.floorMod(target, tabs.size()) != slot) {
            target = slot;
            pos = slot;
        }
        open = 0;
        last = System.nanoTime() / 1_000_000L;
    }

    private int base() {
        return Math.max(48, Math.min(110, Math.min(height / 3, width / 5)));
    }

    private float offsetX(float d) {
        return width / 2f + d * base() * 1.05f;
    }

    private static float scaleFor(float d) {
        return 1f - Math.min(2.5f, Math.abs(d)) * 0.28f;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime() / 1_000_000L;
        float dt = Math.min(0.05f, (now - last) / 1000f);
        last = now;
        pos += (target - pos) * (1f - (float) Math.exp(-dt * 11f));
        open += (1f - open) * (1f - (float) Math.exp(-dt * 10f));

        ctx.fill(0, 0, width, height, fade(0xC0101016, open));
        int cy = height / 2;
        ctx.centeredText(font, "PIKACHU MOD", width / 2, cy - base(), fade(0xFFFFD83A, open));

        // von außen nach innen zeichnen, damit die Mitte oben liegt
        int center = Math.round(pos);
        for (int ring = 3; ring >= 0; ring--) {
            for (int side = -1; side <= 1; side += 2) {
                if (ring == 0 && side > 0) continue;
                int k = center + side * ring;
                card(ctx, k, k - pos, cy);
            }
        }

        int index = tabs.get(Math.floorMod(target, tabs.size()));
        int nameY = cy + base() / 2 + 14;
        ctx.pose().pushMatrix();
        ctx.pose().translate(width / 2f, nameY);
        ctx.pose().scale(1.5f, 1.5f);
        ctx.centeredText(font, Category.ALL.get(index).name(), 0, 0, fade(0xFFFFFFFF, open));
        ctx.pose().popMatrix();
        ctx.centeredText(font, "Scrollen oder Pfeiltasten  ·  Klick zum Öffnen  ·  Esc zum Schließen",
                width / 2, nameY + 24, fade(0xFF9A9AA8, open));

        // Punkte: wo man im Rad ist
        int step = Math.min(8, (width - 20) / tabs.size());
        int x = width / 2 - tabs.size() * step / 2;
        for (int i = 0; i < tabs.size(); i++) {
            boolean on = i == Math.floorMod(target, tabs.size());
            ctx.fill(x + i * step + 1, nameY + 40, x + i * step + 4, nameY + 43,
                    fade(on ? 0xFFFFD83A : 0xFF55555F, open));
        }
    }

    private void card(GuiGraphicsExtractor ctx, int k, float d, int cy) {
        float alpha = Math.max(0f, Math.min(1f, 2.6f - Math.abs(d))) * open;
        if (alpha <= 0.02f) return;
        float scale = scaleFor(d) * (0.85f + 0.15f * open);
        int size = Math.round(base() * scale);
        int index = tabs.get(Math.floorMod(k, tabs.size()));
        float x = offsetX(d);
        boolean middle = Math.abs(d) < 0.5f;

        ctx.pose().pushMatrix();
        ctx.pose().translate(x, cy);
        int h = size / 2;
        ctx.fill(-h - 2, -h - 2, h + 2, h + 2, fade(middle ? 0xFFFFC414 : 0xFF3A3A46, alpha));
        ctx.fill(-h, -h, h, h, fade(middle ? 0xFF2A2618 : 0xFF1B1B22, alpha));
        float icon = size / 24f;
        ctx.pose().scale(icon, icon);
        String id = Category.ALL.get(index).id();
        if (!TabIcons.draw(ctx, id, -8, -8)) ctx.item(icons.get(index), -8, -8);
        ctx.pose().popMatrix();

        // seitliche Karten abdunkeln (Items selbst lassen sich nicht durchsichtig zeichnen)
        if (!middle || alpha < 0.95f) {
            float dark = Math.max(0f, Math.min(0.85f, 1f - alpha + Math.min(1f, Math.abs(d)) * 0.3f));
            ctx.fill((int) x - h, cy - h, (int) x + h, cy + h, fade(0xFF101016, dark));
        }
    }

    private static int fade(int argb, float alpha) {
        int a = (int) ((argb >>> 24) * Math.max(0f, Math.min(1f, alpha)));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    private void openSelected() {
        MixerScreen.lastTab = tabs.get(Math.floorMod(target, tabs.size()));
        this.minecraft.gui.setScreen(new MixerScreen(this));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrolled += scrollY != 0 ? scrollY : -scrollX;
        while (scrolled >= 1) { target--; scrolled--; }
        while (scrolled <= -1) { target++; scrolled++; }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int cy = height / 2;
            int center = Math.round(pos);
            for (int ring = 0; ring <= 2; ring++) {
                for (int side = -1; side <= 1; side += 2) {
                    int k = center + side * ring;
                    float d = k - pos;
                    float half = base() * scaleFor(d) / 2f;
                    if (Math.abs(event.x() - offsetX(d)) <= half && Math.abs(event.y() - cy) <= half) {
                        if (k == target) openSelected();
                        else target = k;
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_A) {
            target--;
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_D) {
            target++;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_SPACE) {
            openSelected();
            return true;
        }
        return super.keyPressed(event); // Esc schließt
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
