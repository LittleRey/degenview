//! How much of the screen the system's own bars take, for the layout to keep clear of.
//!
//! A phone draws the app edge to edge, under the status bar at the top and the gesture bar at the
//! bottom. egui knows how to leave that room — `RawInput::safe_area_insets` is subtracted from the
//! viewport's rectangle to give `Context::content_rect` — but it cannot ask Android itself, so the
//! number comes here and is handed over in `eframe::App::raw_input_hook`.
//!
//! Only Android answers. Every other platform's windows are already inside their own frame, and the
//! insets stay empty, which leaves the desktop's root viewport exactly as it was.

/// The room the status bar, the gesture bar, a notch or a rounded corner take, as egui wants it.
///
/// Android reports the content rectangle of its window as four edges (`AndroidApp::content_rect`,
/// in the window's own pixels); `screen` is the viewport's full rectangle as egui knows it, in
/// points. The difference between them, on each side, is the inset.
///
/// `None` on a platform with none to report, and on Android before the activity exists, so a stale
/// rectangle is never kept.
#[cfg(target_os = "android")]
pub fn insets(screen: eframe::egui::Rect) -> Option<eframe::egui::SafeAreaInsets> {
    let app = crate::paths::android_app()?;
    let content = app.content_rect();
    let (width, height) = (screen.width(), screen.height());
    if width < 1.0 || height < 1.0 {
        return None;
    }
    // The content rectangle is in the window's pixels and `screen` is in points. Android reports a
    // scale factor, so the two are only the same number at 1x; the ratio below converts either way
    // and a value that makes no sense is not trusted.
    let span = (content.right - content.left).max(1) as f32;
    let scale = if (span - width).abs() <= 2.0 {
        1.0
    } else {
        (span / width).clamp(0.25, 8.0)
    };
    let left = (content.left.max(0) as f32 / scale).min(width);
    let top = (content.top.max(0) as f32 / scale).min(height);
    let right = (width - content.right.max(0) as f32 / scale).clamp(0.0, width);
    let bottom = (height - content.bottom.max(0) as f32 / scale).clamp(0.0, height);
    if left <= 0.5 && top <= 0.5 && right <= 0.5 && bottom <= 0.5 {
        return None;
    }
    Some(eframe::egui::SafeAreaInsets(eframe::egui::epaint::MarginF32 {
        left,
        right,
        top,
        bottom,
    }))
}

/// Nothing to report: a desktop window's frame already keeps the system's bars out.
#[cfg(not(target_os = "android"))]
pub fn insets(_screen: eframe::egui::Rect) -> Option<eframe::egui::SafeAreaInsets> {
    None
}
