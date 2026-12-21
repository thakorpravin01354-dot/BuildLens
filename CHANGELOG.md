# BuildLens releases

## v0.2.0 · 21 December 2026 · Native Android source

This version moves the analyzer out of the HTML viewer. Android controls handle editing, highlighting and document selection without JavaScript.

- Read pasted build output or local text files in airplane mode.
- Identify 15 categories and show the first line for each, with a matching excerpt and next steps.
- Preview large files and reject inputs above 2 MiB.
- Try the built-in sample or use the included test logs without a real build failure.

### Known limitations

English patterns can miss localized, multi-line or unusually formatted messages. Some patterns allow up to 512 characters between terms. Results do not establish the root cause. A new analysis replaces an earlier import warning. The screenshots cover one Android device. No signed binary accompanies this release.

## Earlier prototypes

The 0.1.x HTML prototypes relied on a JavaScript-enabled viewer. A phone viewer showed the example with inactive controls. The exact cause was not isolated. These prototypes are separate from this Android source tree.
