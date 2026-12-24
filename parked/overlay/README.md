# The overlay, set aside

Boxes, names, health, distance and lines around players, mobs, items and blocks. It was part of Astravex 1.7.0 and is not
built into the mod while it lies here.

- `files/` holds the overlay's own classes and tests, in the same folders they belong to in the project.
- `connections.patch` holds its changes to the other files: menu page, options, hotkeys, commands, settings, icon and README.

## Putting it back

From the Astravex folder, in Git Bash:

```sh
cp -r parked/overlay/files/. .
git apply --3way parked/overlay/connections.patch
./gradlew build
```

If other files have changed a lot since then, `--3way` marks the places that need a look. The whole version is also in git
under the tag `v1.7.0`.
