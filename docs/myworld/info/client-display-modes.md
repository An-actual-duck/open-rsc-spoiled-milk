# Desktop display modes

In the desktop OpenGL client, **Graphics → Window mode** switches between two choices.

- **Windowed** has a title bar and resize handles. Use the system maximize and restore controls to expand it to the desktop work area and return it to its previous size. The desktop taskbar remains available.
- **Borderless** fills the primary monitor, including the taskbar area. Switching to another application leaves the game open at full size behind it.

Borderless is the default. A saved `opengl_window_mode=fullscreen` opens in Borderless, as does the older `borderless-fullscreen` spelling. Existing Windowed settings retain their saved position and size. The two modes share an OpenGL context.

The window lifecycle fixture covers mode selection, migration, restoration and minimized coordinates. Run it with `python3 tests/myworld/test-opengl-window-viewport-extraction.py`.
