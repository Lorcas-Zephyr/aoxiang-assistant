# API stability

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/api-stability.md)

Upgrading Mochi should not make you change your code. Public APIs stay as they are, and new ones are added beside them.

## What to expect from an upgrade

| Change | Example | Effect on your code |
|---|---|---|
| Patch | 0.6.0 → 0.6.1 | Bug fixes only. No code changes |
| Minor | 0.6 → 0.7 | New features. Existing code still compiles, possibly with deprecation warnings |
| Major | 0.x → 1.0 | APIs deprecated earlier may be removed. The changelog lists migration steps |

An API that is being replaced is first marked `@Deprecated`, and Android Studio can apply the replacement for you. It stays for at least one more full minor series and is removed only in a major release.

No public signature was removed or changed between 0.4.0 and 0.7.1. Upgrading from 0.3 to 0.4 does include breaking changes. See the [changelog](../../CHANGELOG.md).

## What is not covered

- The desktop target and the native Windows build are in Alpha. Their APIs may change.
- Liquid glass is in Beta. Its appearance may change, but its API follows the rules above.
- Default animation timings, colors and sizes may be adjusted. The changelog records these changes.
- `internal` declarations and code in the demo app are not public API.

## Rules for maintainers

When you change the library, handle public APIs in this order.

1. **Look for a way to leave the API alone.** Don’t touch a public signature for something an internal change can solve. Put new options in the existing `MochiXxxDefaults`, `behavior` or `colors` first.
2. **Add, don’t change.** A new parameter needs a default value. Place it after the existing optional parameters and before the trailing content slot. Keep the old signature as an overload marked `@Deprecated(level = DeprecationLevel.HIDDEN)` so that compiled libraries and apps keep working.
3. **Add sparingly.** Every public API has to be maintained for a long time, so it needs a real use. When in doubt, start with `internal`.
4. **Get approval for a break you can’t avoid.** Before you remove, rename or change the parameters or return type of an API, tell the maintainer which API it is, why it has to change, who is affected and how to migrate. Start only after they agree.

List every added, deprecated or changed public API in your summary of the work and in the changelog. If there are none, say “No public API changes”.

### Automated check

```bash
python .github/scripts/check_api_compat.py
```

The script compares the `.api` files in each module’s `api/android` directory with the latest release and fails if an API was removed or changed. CI and the release workflow both run it. Update the `.api` files with `./gradlew apiDump` before running the script.

Add each approved break to `.github/api-breaks.txt`, copied line by line from the script’s output. Clear the file after the release.
