# Gallery viewer, grid, delete with Undo, look swipe, Intensity, Save copy (emulator, Android 17, API 37)

| Check | Verdict | Detail |
|---|---|---|
- Photo: content://media/external/images/media/25
| Take a photo | PASS | - |
| Thumbnail opens the viewer with Favourite, Looks, Edit, Share, Delete, and Phone gallery under ⋮ | PASS | - |
- Heart: IS_FAVORITE set to 1 and back to 0 in MediaStore, no system dialog for an own photo
| The heart adds the photo to the phone's Favourites and takes it out | PASS | - |
| A tap hides the bars and another brings them back | PASS | - |
| Grid button shows the grid with a 'Today' header | FAIL | IllegalStateException: grid title 'PresetCam photos' not shown after tapping All photos |
| Delete then Undo keeps the photo in MediaStore | FAIL | IllegalStateException: Not on screen: BySelector [DESC='\QDelete\E'] |
- Swiped to Rich contrast
| Swiping across the photo changes the look | PASS | - |
- Intensity: dragged past the right end → 100 %, past the left end → 0 %, tapped at 35 % → 33 %
| Intensity slider stays within 0..100 % (reduce only) | PASS | - |
| Save copy writes a new photo and leaves the original unchanged | FAIL | IllegalStateException: Timed out after 180s waiting for copy saved |
- Remembered: Rich contrast at 33 %
| Closing the looks view remembers the look in GalleryViewModel | PASS | - |

3 check(s) failed.
- Grid button shows the grid with a 'Today' header: IllegalStateException: grid title 'PresetCam photos' not shown after tapping All photos
- Delete then Undo keeps the photo in MediaStore: IllegalStateException: Not on screen: BySelector [DESC='\QDelete\E']
- Save copy writes a new photo and leaves the original unchanged: IllegalStateException: Timed out after 180s waiting for copy saved
