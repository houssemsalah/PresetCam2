# Gallery viewer, grid, delete with Undo, look swipe, Intensity, Save copy (emulator, Android 17, API 37)

| Check | Verdict | Detail |
|---|---|---|
- Photo: content://media/external/images/media/25
| Take a photo | PASS | - |
| Thumbnail opens the viewer with Favourite, Looks, Edit, Share, Delete, and Phone gallery under ⋮ | PASS | - |
- Heart: IS_FAVORITE set to 1 and back to 0 in MediaStore, no system dialog for an own photo
| The heart adds the photo to the phone's Favourites and takes it out | PASS | - |
| A tap hides the bars and another brings them back | PASS | - |
| Grid button shows the grid with a 'Today' header | PASS | - |
- Delete: trashed (hidden from default queries) = yes; after Undo back in MediaStore and the gallery list
| Delete then Undo keeps the photo in MediaStore | PASS | - |
- Swiped to Rich contrast
| Swiping across the photo changes the look | PASS | - |
- Intensity: dragged past the right end → 100 %, past the left end → 0 %, tapped at 35 % → 34 %
| Intensity slider stays within 0..100 % (reduce only) | PASS | - |
- Copy 1280×960; original size 289231 → 289231 bytes, modified 1798140330 → 1798140330
| Save copy writes a new photo and leaves the original unchanged | PASS | - |
- Remembered: Rich contrast at 34 %
| Closing the looks view remembers the look in GalleryViewModel | PASS | - |

0 check(s) failed.
