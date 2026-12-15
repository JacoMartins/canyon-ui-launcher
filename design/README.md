# Design loop

Real screens of the app, rendered on the JVM (Robolectric, native graphics) and captured with Roborazzi. No emulator or phone is needed.

- `app/src/test/.../design/DesignShots.kt`: one test per screen and mode. Add a screen with one line.
- `design/render.sh [filter] [-m note]`: re-render (about 10 s once Gradle is warm) and rebuild `design/board/`.
- `design/board/index.html`: the live board, with light and dark side by side and a before/after wipe. It is published as a claude.ai artifact.

The renderer is test-only: the app's build and APK don't change. The normal test run leaves the screenshots out; they run only with `-Pdesign` (render.sh passes it).
