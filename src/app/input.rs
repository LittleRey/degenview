//! What the soft keyboard typed, handed to egui as events.
//!
//! egui takes typed characters as `egui::Event::Ime(ImeEvent::Commit(_))`; everything else a text
//! field receives is a physical key. A phone has no physical keys, so without those events a field
//! can be focused, the keyboard can appear, and no character ever arrives — which is exactly what
//! happens on Android today: winit's Android backend calls `show_soft_input` when egui asks to
//! allow IME text, but never turns what the keyboard composes into a `winit::event::Ime`, so
//! egui-winit has nothing to forward.
//!
//! The text is therefore taken where the IME delivers it (`MainActivity`,
//! `onCreateInputConnection`), parked in a queue, and drained here once per frame inside
//! `raw_input_hook`, which is the one place a frame's `RawInput` can still be added to.

/// The characters typed since the last frame, as the events egui knows how to read.
///
/// Empty on every platform but Android, where there is no other way to type.
#[cfg(target_os = "android")]
pub fn typed_events() -> Vec<eframe::egui::Event> {
    let mut events = Vec::new();
    if let Some(text) = crate::safe_area::take_typed() {
        if !text.is_empty() {
            events.push(eframe::egui::Event::Ime(
                eframe::egui::ImeEvent::Commit(text),
            ));
        }
    }
    if crate::safe_area::take_backspace() {
        // The same key egui's own fields take a backspace as: a field deletes on `Backspace`
        // pressed, which is what a desktop keyboard sends.
        events.push(eframe::egui::Event::Key {
            key: eframe::egui::Key::Backspace,
            physical_key: None,
            pressed: true,
            repeat: false,
            modifiers: eframe::egui::Modifiers::NONE,
        });
    }
    events
}

/// Nothing to report: a desktop keyboard writes into egui directly.
#[cfg(not(target_os = "android"))]
pub fn typed_events() -> Vec<eframe::egui::Event> {
    Vec::new()
}
