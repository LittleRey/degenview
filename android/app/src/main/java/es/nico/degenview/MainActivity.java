package es.nico.degenview;

import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.androidgamesdk.GameActivity;

// The Android shell around the Rust library. `android-activity` starts `android_main` itself, so
// the Activity only has to exist, declare the game-activity theme and hand the surface over.
//
// It does two things the Rust side cannot do for itself:
//
//  * It measures how much of the screen the system's bars take. The NDK exposes the window's
//    content rectangle, which on a phone that draws under the bars is the whole window, so the
//    difference comes out zero and the app paints over the status bar. `WindowInsets` is the API
//    that knows.
//  * It captures typed text. winit's Android backend pops the keyboard up (`set_ime_allowed`
//    calls `show_soft_input`) but never turns what the keyboard composes into an `Ime` event, so
//    egui receives no characters: a field can be focused and the keyboard shown, and nothing
//    arrives. The text is taken here instead, where the IME delivers it, and parked in a queue the
//    library drains each frame (`src/safe_area.rs`, `src/app/input.rs`).
public class MainActivity extends GameActivity {
    static {
        // The library `cargo ndk` put in `jniLibs`; its name is the crate's, without the prefix
        // and suffix the platform adds.
        System.loadLibrary("degenview");
    }

    /// The insets last measured, in physical pixels.
    private static int insetLeft = 0;
    private static int insetTop = 0;
    private static int insetRight = 0;
    private static int insetBottom = 0;

    /// The display's pixels per point, so the library can turn the insets into points.
    private static float density = 1.0f;

    /// Typed text waiting for the library to take it. A committed string is appended here and
    /// drained on the render thread; the IME runs on the UI thread, so the two need a lock.
    private static final StringBuilder TYPED = new StringBuilder();
    private static boolean backspacePending = false;

    public static synchronized int getInsetLeft() {
        return insetLeft;
    }

    public static synchronized int getInsetTop() {
        return insetTop;
    }

    public static synchronized int getInsetRight() {
        return insetRight;
    }

    public static synchronized int getInsetBottom() {
        return insetBottom;
    }

    public static synchronized float getDensity() {
        return density;
    }

    /// The text typed since the last call, emptied as it is read.
    public static synchronized String takeTyped() {
        if (TYPED.length() == 0) {
            return "";
        }
        String text = TYPED.toString();
        TYPED.setLength(0);
        return text;
    }

    /// Whether a backspace arrived since the last call, cleared as it is read.
    public static synchronized boolean takeBackspace() {
        boolean had = backspacePending;
        backspacePending = false;
        return had;
    }

    /// The text the field currently holds, so the IME can show it and place its cursor.
    private String committed = "";

    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        InputConnection base = super.onCreateInputConnection(outAttrs);
        if (base == null) {
            return null;
        }
        return new InputConnectionWrapper(base, true) {
            @Override
            public boolean commitText(CharSequence text, int newCursorPosition) {
                record(text);
                return super.commitText(text, newCursorPosition);
            }

            @Override
            public boolean setComposingText(CharSequence text, int newCursorPosition) {
                // The composing region is what a Chinese IME shows as candidates; it is only real
                // once committed, which `commitText` reports. Nothing is taken from here.
                return super.setComposingText(text, newCursorPosition);
            }

            @Override
            public boolean deleteSurroundingText(int beforeLength, int afterLength) {
                if (beforeLength > 0) {
                    synchronized (MainActivity.class) {
                        backspacePending = true;
                    }
                }
                return super.deleteSurroundingText(beforeLength, afterLength);
            }

            @Override
            public boolean sendKeyEvent(android.view.KeyEvent event) {
                if (event.getKeyCode() == android.view.KeyEvent.KEYCODE_DEL
                        && event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                    synchronized (MainActivity.class) {
                        backspacePending = true;
                    }
                    return true;
                }
                return super.sendKeyEvent(event);
            }
        };
    }

    /// Appends what the IME committed, for the library to fold into the focused field.
    private void record(CharSequence text) {
        if (text == null || text.length() == 0) {
            return;
        }
        synchronized (MainActivity.class) {
            TYPED.append(text);
            committed += text;
        }
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        measureInsets();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            measureInsets();
        }
    }

    /// Reads the system bars' room into the statics above. Called whenever the window is attached
    /// or focused, which is when Android recalculates it.
    private void measureInsets() {
        View view = getWindow().getDecorView();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
            synchronized (MainActivity.class) {
                insetLeft = bars.left;
                insetTop = bars.top;
                insetRight = bars.right;
                insetBottom = bars.bottom;
                density = getResources().getDisplayMetrics().density;
            }
            return windowInsets;
        });
        // Asking once reaches the listener above with the current values.
        ViewCompat.requestApplyInsets(view);
    }
}
