package dev.consolepad.split;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Mapa de un jugador, en una ventana de su region (se abre con "Mapa" en la pagina Cooperativo de la rueda): el mismo mapa grande que el del cuarto
 * cuadrante, con todos los jugadores y los marcadores. A (clic) sobre el mapa pone un marcador del jugador en ese punto; X (clic derecho) quita el
 * marcador mas cercano. Los marcadores los ven todos (mapa, minimapa, indicador del companero y una columna de luz en el mundo).
 */
public final class MapScreen extends PlayerMenuScreen {
    private BigMap.View view;
    private int winL, winT, winW, winH;

    public MapScreen(int slot) {
        super(slot, I18n.lit("Mapa"));
    }

    @Override
    protected boolean drawsTitle() {
        return false;
    }

    @Override
    protected void init() {
        int avail = footerY() + ROW_H - 2;
        winW = Math.min(this.width - 8, Math.max(220, Math.round(this.width * 0.84f)));
        winH = Math.min(avail - 8, Math.max(150, Math.round(avail * 0.92f)));
        winL = (this.width - winW) / 2;
        winT = Math.max(4, (avail - winH) / 2);
        addRenderableWidget(new WinStyle.WinButton(winL + 1, winT + 1, WinStyle.HEADER_H - 2, WinStyle.HEADER_H - 2, I18n.lit("<"), b -> this.onClose()));
        int by = winT + winH - 19, bw = (winW - 12) / 2;
        addRenderableWidget(new WinStyle.WinButton(winL + 4, by, bw, 16, I18n.lit("Poner marcador aquí"), b -> Coop.placeMarkerHere(slot)));
        addRenderableWidget(new WinStyle.WinButton(winL + 8 + bw, by, bw, 16, I18n.lit("Quitar mis marcadores"), b -> Coop.clearMarkers(slot)));
    }

    /** Zona del mapa dentro de la ventana: {x, y, ancho, alto}. */
    private int[] mapRect() {
        int top = winT + WinStyle.HEADER_H + 2;
        return new int[] {winL + 4, top, winW - 8, winT + winH - 23 - top};
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        WinStyle.window(g, this.font, winL, winT, winW, winH, this.title);
        view = BigMap.render(Minecraft.getInstance(), g, mapRect());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        String help = I18n.tr("Pulsa sobre el mapa para poner un marcador");
        int[] r = mapRect();
        g.drawString(this.font, this.font.plainSubstrByWidth(help, r[2] - 6), r[0] + 3, r[1] + r[3] - 11, 0xFFE0E0E0, true);
        if (view != null && view.inside(mouseX, mouseY)) { // cruz donde ira el marcador
            g.fill(mouseX - 4, mouseY, mouseX + 5, mouseY + 1, 0xFFFFFFFF);
            g.fill(mouseX, mouseY - 4, mouseX + 1, mouseY + 5, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        return clickMap(mx, my, button);
    }

    /** A sobre el mapa pone un marcador en ese punto; X quita el mas cercano (a menos de 8 pixeles del mapa). */
    private boolean clickMap(double mx, double my, int button) {
        BigMap.View v = view;
        if (v == null || !v.inside(mx, my)) return false;
        double[] w = v.toWorld(mx, my);
        if (button == 0) Coop.placeMarker(slot, v.dim(), w[0], w[1]);
        else if (button == 1) Coop.removeMarkerNear(v.dim(), w[0], w[1], 8.0 * BigMap.COVER / v.size());
        else return false;
        return true;
    }

    /** Pruebas: pulsa (0) o pulsa con X (1) en el centro del mapa; false si aun no se ha dibujado. */
    public boolean clickCenterForTest(int button) {
        BigMap.View v = view;
        if (v == null) return false;
        return clickMap(v.x0() + v.size() / 2.0, v.y0() + v.size() / 2.0, button);
    }

    /** Pruebas: el mundo en el centro del mapa {x, z}. */
    public double[] centerWorldForTest() {
        BigMap.View v = view;
        return v == null ? null : v.toWorld(v.x0() + v.size() / 2.0, v.y0() + v.size() / 2.0);
    }
}
