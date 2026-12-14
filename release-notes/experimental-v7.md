> [!WARNING]
> **Pastaboard Experimental is not guaranteed to work.** This build is signed with the same **temporary key** as v4 to v6, so it updates over them, but **not over v3 or older**: uninstall the old Experimental first. Stable Pastaboard isn't affected.

## What's new in v7: jelly

- **Expressive background.** A new shapes background (Settings → Background → Shapes → Expressive) where Home's shapes bounce around behind your keys. It's the first background that moves, and it pauses while the keyboard is closed. Keys see the shapes through their transparency instead of frosted glass.
- **Real outlines.** Shapes on Home and on the keyboard now bump into each other, and bounce off the edges, where their outlines really are, instead of at invisible circles. A clover's leaves touch first; a gem's point hits before its side.
- **Jelly squish.** Shapes flatten in the direction they were hit and wobble back on a spring, overshooting into a stretch before they settle.
- **Updates from the website.** The app gets new versions from the Pastaboard website (`stuff/apks/experimental.json`), falling back to the same file in the repository and then to GitHub Releases.

## Known issues

- Copying data **from Experimental back to stable Pastaboard** still doesn't work while Experimental uses the temporary key.
- The moving background was checked with automated tests, not yet on a real phone.
