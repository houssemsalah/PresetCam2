# Photo editor in style A

A design proposal: build it once the user says yes. Pictures: `reference/editor-style-A/` (six screens, 1440 px wide, plus one overview). The button and icon rules are in `STYLE-A.md`. Sizes are in dp on a 412 x 892 screen.

## Every screen
- Background: neutral near-black `#0A0A0B`, no coloured light, so photo colours are judged correctly.
- Top (y 44): X, undo, redo as thin icons; "Save" as a white pill, 44 high. In Crop it says "Done".
- Photo: 366 x 488 at y 100, corner 28. Other shapes fit whole inside that place.
- Bottom (y 808): Looks, Adjust, Portrait, AI, Crop as text. The active one is a white pill. No box around the row.
- Compare: hold the icon at the photo's lower right to see the original; tap it for the before and after screen.

## Screens
1. **Adjust:** "Auto" on the photo. Groups Light, Colour, Effects, Detail. Tools are a thin icon, a name and a value. The active tool gets a white 42 dp circle. A straight ruler replaces the arc dial. Double tap the value to reset.
2. **Looks:** look name on the photo, groups, strip 56 x 70 with a white border on the active look, strength slider.
3. **Portrait:** groups Skin, Face shape, Makeup, Body; then the same tools and ruler.
4. **AI:** two columns with icon, name and a short line: Remove, Heal, Lens blur, AI eraser, AI denoise, AI detail.
5. **Crop:** shapes in one row, turn and flip icons, ruler for straightening.
6. **Before and after:** split with a white line and handle, and a list of the changes.

## Keep
Every tool in the app stays reachable, also those not in the pictures: curves, colour mix, masks, white balance picker, history, copy and paste edits, imported looks, brush mode, model downloads. Tool rows scroll sideways. Numbers in the pictures are examples.
