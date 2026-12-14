> [!WARNING]
> **Pastaboard Experimental is not guaranteed to work.** This build is signed with the same **temporary key** as v4 to v7, so it updates over them, but **not over v3 or older**: uninstall the old Experimental first. Stable Pastaboard isn't affected.

## What's new in v8: Expressives

- **A whole new Expressives row** in Settings → Background, with four moving backgrounds:
  - **Float**: the old Expressive. Shapes drift around and squish like jelly when they bump.
  - **Bounce**: the same shapes, falling and bouncing off the floor. They flatten against it and pop back up.
  - **Spin**: the same shapes, each spinning at its own pace while it drifts.
  - **React**: the same shapes, waking up as you type. Each key press shoves nearby shapes and squishes the rest toward the key; type fast and they all speed up, stop and they calm down.
- **Settings for each one.** Pick an Expressive and a "Tune" section appears with: **Jellyness** (rigid to very wobbly), **Shape count** (1 to 24), **Speed**, **Shape size**, **Shape opacity**, a style setting (**Bounciness**, **Spin pace** or **Reaction**), and a chip for every shape to turn it on or off. Each style remembers its own settings, and Reset puts one back.
- Key blur and Move & crop are hidden for Expressives, since there's no still picture behind the keys.

## Known issues

- Copying data **from Experimental back to stable Pastaboard** still doesn't work while Experimental uses the temporary key.
- The Expressives were built and checked to compile, but not tried on a real phone yet.
