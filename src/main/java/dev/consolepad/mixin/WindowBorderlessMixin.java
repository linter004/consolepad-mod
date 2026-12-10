package dev.consolepad.mixin;

import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.ScreenManager;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import dev.consolepad.split.Borderless;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pantalla completa sin bordes (F11 y la opcion de video): con {@link Borderless#enabled()} la pantalla completa no toma el monitor en
 * exclusiva (que se queda negro o bloqueado al cambiar de ventana), sino que la ventana pierde los bordes y cubre su monitor a la
 * resolucion del escritorio. Al salir se devuelven los bordes y vanilla recoloca la ventana donde estaba.
 */
@Mixin(Window.class)
public abstract class WindowBorderlessMixin {
    @Shadow private boolean fullscreen;
    @Shadow private int x;
    @Shadow private int y;
    @Shadow private int width;
    @Shadow private int height;
    @Shadow private int windowedX;
    @Shadow private int windowedY;
    @Shadow private int windowedWidth;
    @Shadow private int windowedHeight;
    @Shadow @Final private long window;
    @Shadow @Final private ScreenManager screenManager;

    @Inject(method = "setMode", at = @At("HEAD"), cancellable = true)
    private void consolepad$borderless(CallbackInfo ci) {
        boolean wanted;
        try {
            wanted = Borderless.enabled();
        } catch (Throwable t) { // ajustes sin cargar todavia: como vanilla
            wanted = false;
        }
        if (this.fullscreen && wanted) {
            Monitor monitor = this.screenManager.findBestMonitor((Window) (Object) this);
            if (monitor == null) return; // vanilla avisa y se queda en ventana
            boolean onMonitor = GLFW.glfwGetWindowMonitor(this.window) != 0L;
            if (!onMonitor && !Borderless.active) { // se guarda la ventana de antes, como hace vanilla
                this.windowedX = this.x;
                this.windowedY = this.y;
                this.windowedWidth = this.width;
                this.windowedHeight = this.height;
            }
            VideoMode mode = monitor.getCurrentMode();
            // Valores en variables propias: quitar los bordes dispara en el acto los avisos de movimiento y tamano de la ventana, que
            // sobrescriben x/y/width/height con los de antes (medido: se pedia 533,300 854x480 en vez del monitor).
            int mx = monitor.getX(), my = monitor.getY(), mw = mode.getWidth(), mh = mode.getHeight();
            GLFW.glfwSetWindowAttrib(this.window, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
            if (onMonitor) GLFW.glfwSetWindowMonitor(this.window, 0L, mx, my, mw, mh, GLFW.GLFW_DONT_CARE); // de exclusiva a ventana
            GLFW.glfwSetWindowPos(this.window, mx, my);
            GLFW.glfwSetWindowSize(this.window, mw, mh);
            this.x = mx;
            this.y = my;
            this.width = mw;
            this.height = mh;
            Borderless.active = true;
            ci.cancel();
        } else if (Borderless.active) { // sale de la pantalla completa sin bordes: vanilla hace el resto
            GLFW.glfwSetWindowAttrib(this.window, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
            Borderless.active = false;
        }
    }
}
