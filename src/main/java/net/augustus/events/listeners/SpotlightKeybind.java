package net.augustus.events.listeners;

import net.augustus.events.EventKey;
import net.augustus.events.EventManager;
import org.lwjgl.input.Keyboard;

/**
 * Opens the Spotlight command palette with {@code Ctrl+K}.
 *
 * <p>WHY a key-bus listener rather than a module bind: the client dispatches {@link KeyListener#postKey}
 * for every keyboard event from the game loop <em>before</em> the current screen sees it, so one listener
 * can serve both places the palette is wanted from - the world (no screen open) and on top of any menu -
 * without every screen having to know about it. Cancelling the event is what keeps the combo from reaching
 * the vanilla key bindings as well (Ctrl+K is otherwise unbound here, but a bind added later would silently
 * double-fire).</p>
 *
 * <p>Repeats are ignored: LWJGL reports the combo again every few milliseconds while the keys stay down,
 * and without this guard the palette would flap open and shut for as long as Ctrl+K was held.</p>
 */
public final class SpotlightKeybind implements KeyListener {
   /** Key code of {@code K}; the only key this listener reacts to. */
   private static final int KEY_K = Keyboard.KEY_K;

   private static SpotlightKeybind instance;

   private SpotlightKeybind() {
   }

   /** Registers the listener once, from {@code Augustus#initializeClient}. */
   public static void register() {
      if (instance != null) {
         return;
      }

      instance = new SpotlightKeybind();
      EventManager.getEventBus().subscribe(EventKey.ID, instance);
   }

   @Override
   public void onKeyboardKey(EventKey event) {
      if (!event.isPressed() || event.isMouse() || event.getKeyCode() != KEY_K) {
         return;
      }
      if (!Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) && !Keyboard.isKeyDown(Keyboard.KEY_RCONTROL)) {
         return;
      }
      if (Keyboard.isRepeatEvent()) {
         return;
      }

      net.augustus.ui.spotlight.SpotlightScreen.toggle();
      event.setCancelled(true);
   }
}