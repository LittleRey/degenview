// The Android shell around the Rust library. `android-activity` starts `android_main` itself, so
// the Activity only has to exist, declare the game-activity theme and hand the surface over.
package es.nico.degenview;

import com.google.androidgamesdk.GameActivity;

public class MainActivity extends GameActivity {
    static {
        // The library `cargo ndk` put in `jniLibs`; its name is the crate's, without the prefix
        // and suffix the platform adds.
        System.loadLibrary("degenview");
    }
}
