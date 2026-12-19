# Sample photos for the UI and processing tests

All four come from scikit-image's bundled sample data (skimage/data).

- astronaut.png: Eileen Collins, NASA Great Images database. Public domain.
- coffee.png: coffee cup, photographer Rachel Michetti (Pikolo Espresso Bar). CC0.
- chelsea.png: Chelsea the cat, photographer Stefan van der Walt. CC0.
- rocket.jpg: DSCOVR launch on Falcon 9, SpaceX. Released into the public domain by SpaceX.

The UI test workflow also downloads larger public-domain NASA portraits from Wikimedia Commons
into `samples/extra/` at build time (not committed). Tests run without them if the download fails.
