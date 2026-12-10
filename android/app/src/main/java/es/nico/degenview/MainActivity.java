// The Android shell around the Rust library. `android-activity` starts `android_main` itself, so
// the Activity only has to exist, declare the game-activity theme and hand the surface over.
//
// It also measures how much of the screen the system's bars take. The Rust side cannot ask: the
// NDK exposes the window's content rectangle, which on a phone that draws under the bars is the
// whole window, so the difference comes out zero and the app paints over the status bar — which
// then cannot be pulled down. `WindowInsets` is the API that knows, so the numbers are read here
// and handed across through a static the Rust side reads.
package es.nico.degenview;

import android.os.Build;
import android.view.View;
import android.view.WindowInsets;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.androidgamesdk.GameActivity;

public class MainActivity extends GameActivity {
    static {
        // The library `cargo ndk` put in `jniLibs`; its name is the crate's, without the prefix
        // and suffix the platform adds.
        System.loadLibrary("degenview");
    }

    /// The insets last measured, in physical pixels: left, top, right, bottom.
    private static final int[] INSETS = new int[4];

    /// The device's pixels per point, so the Rust side can turn the insets into points.
    private static float density = 1.0f;

    /// Read by `src/safe_area.rs`; each entry is one side, in physical pixels.
    public static synchronized void writeInsets(int left, int top, int right, int bottom, float dpi) {
        INSETS[0] = left;
        INSETS[1] = top;
        INSETS[2] = right;
        INSETS[3] = bottom;
        density = dpi;
    }

    public static synchronized int[] readInsets() {
        return new int[] {INSETS[0], INSETS[1], INSETS[2], INSETS[3]};
    }

    public static synchronized float readDensity() {
        return density;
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

    /// Reads the system bars' room and parks it for the Rust side. Called whenever the window is
    /// attached, focused or resized, which is when Android recalculates it.
    private void measureInsets() {
        View view = getWindow().getDecorView();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            WindowInsetsCompat compat = windowInsets;
            Insets bars = compat.getInsets(
                WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            writeInsets(bars.left, bars.top, bars.right, bars.bottom,
                getResources().getDisplayMetrics().density);
            return windowInsets;
        });
        // Asking once reaches the listener above with the current values.
        ViewCompat.requestApplyInsets(view);
    }
}
