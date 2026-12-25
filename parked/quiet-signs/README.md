# Quiet signs and anvils, set aside

Kept translated text on signs and in anvils from going back to the server. It was part of Astravex 1.7.4 and is not built
into the mod while it lies here. It changes what is sent to the server, which Hypixel's rules on modifications do not allow.

- `files/` holds the feature's own classes and tests, in the same folders they belong to in the project.
- `connections.patch` holds its changes to the other files: the option in Customize, setting, mixin list, test list and README.

## Putting it back

From the Astravex folder, in Git Bash:

```sh
cp -r parked/quiet-signs/files/. .
git apply --3way parked/quiet-signs/connections.patch
./gradlew build
```

If other files have changed a lot since then, `--3way` marks the places that need a look. The whole version is also in git
under the tag `v1.7.4`.
