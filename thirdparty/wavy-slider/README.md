# Vendored wavy-slider

Vendored copy of [wavy-slider](https://github.com/mahozad/wavy-slider) v2.2.0
(Apache License 2.0, by Mahdi Hosseinzadeh), replacing the
`ir.mahozad.multiplatform:wavy-slider` artifact. Only `Core.kt` and the `material3` variant are
vendored; the Material 2 variant, the AOSP reference file, upstream tests and the showcase apps are
omitted.

## Why

The published 2.2.0 re-implements Material3's `Slider` on top of `SliderState` internals that
Material3 1.13 removed (the callbacks held on the state, `gestureEndAction`, `valueRange`, the
`SliderState(value, steps, onValueChangeFinished, valueRange)` constructor). Against 1.13 every
`WavySlider` crashes with `NoSuchMethodError` the moment it composes — the playback seek bar and
the playback speed sheet.

## Local patches (marked `CAMPFIRE PATCH` in source)

- `material3/WavySlider.kt`
  - `WavySliderImpl` delegates to Material3's public `Slider(state, onValueChange, …)` instead of
    re-implementing it; `sliderSemantics`, `sliderTapModifier`, `SliderComponents` and
    `slideOnKeyEvents` are removed because that `Slider` provides them. The wavy track drawing is
    untouched.
  - The value-based `WavySlider` builds its `SliderState` with the 1.13 constructor and passes the
    callbacks alongside it; the state-based `WavySlider` takes `onValueChange` and
    `onValueChangeFinished` parameters.

Everything else is identical to upstream — keep it that way so re-syncs are trivial diffs.
Remove this module (and go back to the artifact) once an upstream release supports Material3 1.13.

## License attribution

Not being a Maven dependency, this module is credited on the licenses screen through
`config/aboutlibraries/libraries/wavy-slider.json`. After a re-sync, bump the version there
(it must match this README) and regenerate the desktop and iOS definitions with
`./gradlew :app:desktop:exportLibraryDefinitions :app:ios:exportLibraryDefinitions`. Delete those
files along with this module. `VendoredLicenseAttributionTest` in `:ui:attribution` checks all of it.
