package dev.consolepad.split;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Aspecto de los menus de Minecraft for Windows para los menus de cada jugador: ventana con marco oscuro, cabecera clara con el titulo en oscuro,
 * cuerpo gris oscuro translucido y botones claros con relieve (azul el elegido).
 */
public final class WinStyle {
    private WinStyle() {}

    public static final int HEADER_H = 18;
    public static final int FRAME = 0xFF1A1A1B, HEADER = 0xFFB4B5B8, HEADER_EDGE = 0xFF6E6F72, BODY = 0xF02E2E31, SIDE = 0xF0232325;
    public static final int BTN = 0xFFA9AAAD, BTN_HI = 0xFFBDBEC1, BTN_LO = 0xFF67686B, SEL = 0xFF6F92CC, SEL_HI = 0xFF8AA8DA, SEL_LO = 0xFF4A6AA3;
    /** Linea clara de arriba de los botones (menos blanca que la de antes, que brillaba demasiado). */
    public static final int BTN_TOP = 0xFFC8C9CC;
    public static final int DARK_TEXT = 0xFF2B2B2B, RULE = 0xFF45454A, ON = 0xFF3C8527, ON_EDGE = 0xFF1E4A12;

    /** Boton claro con relieve (o azul si esta elegido). */
    public static void bevel(GuiGraphics g, int x, int y, int w, int h, boolean selected, boolean hover) {
        int face = selected ? SEL : hover ? BTN_HI : BTN;
        g.fill(x, y, x + w, y + h, FRAME);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, face);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, selected ? SEL_HI : BTN_TOP);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, selected ? SEL_LO : BTN_LO);
    }

    /** Ventana: marco, cabecera clara con el titulo centrado en oscuro y cuerpo oscuro. (x, y, w, h) incluye la cabecera. */
    public static void window(GuiGraphics g, Font font, int x, int y, int w, int h, Component title) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, FRAME);
        g.fill(x, y, x + w, y + HEADER_H - 1, HEADER);
        g.fill(x, y, x + w, y + 1, BTN_TOP);
        g.fill(x, y + HEADER_H - 2, x + w, y + HEADER_H - 1, HEADER_EDGE);
        g.fill(x, y + HEADER_H - 1, x + w, y + h, BODY);
        if (title != null) {
            String t = font.plainSubstrByWidth(title.getString(), w - 2 * HEADER_H);
            Component shown = t.length() == title.getString().length() ? title : Component.literal(t);
            g.drawString(font, shown, x + w / 2 - font.width(shown) / 2, y + (HEADER_H - 8) / 2, DARK_TEXT, false);
        }
    }

    /** Boton de los menus de jugador con el relieve claro de Windows y el texto en oscuro (gris si esta desactivado). */
    public static final class WinButton extends Button {
        public WinButton(int x, int y, int w, int h, Component text, OnPress press) {
            super(x, y, w, h, text, press, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean hot = this.active && this.isHoveredOrFocused();
            bevel(g, getX(), getY(), width, height, hot, false);
            Font font = Minecraft.getInstance().font;
            String text = font.plainSubstrByWidth(getMessage().getString(), width - 8);
            Component shown = text.length() == getMessage().getString().length() ? getMessage() : Component.literal(text);
            g.drawString(font, shown, getX() + width / 2 - font.width(shown) / 2, getY() + (height - 8) / 2, this.active ? DARK_TEXT : 0xFF77777A, false);
        }
    }
}
