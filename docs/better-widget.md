# The Better Widget

Pastaboard Experimental has a stats and theme widget for homescreens that know
[Better Widgets](https://github.com/rigatoni534/Hearth/tree/betterwidgets), like Hearth 1.1.0 and newer.
The homescreen finds it through the manifest, asks the user, and draws it. Nothing here is specific to Hearth.

- Provider: `widget/PastaboardWidgets.kt`, authority `<applicationId>.betterwidgets`
- List of widgets: `res/xml/better_widgets.xml`. One widget, `stats_theme`. Its id is saved on homescreens, so don't change it.
- `com/rigatoni534/betterwidgets/BetterWidgets.kt` is an unchanged copy from the link above. Update it there, not here.
- Who gets an answer: only the homescreen the user picked. It sees counts and theme colors, never anything typed.

| Action | Value | Does |
| --- | --- | --- |
| `theme` | a theme id | Switches the keyboard's theme. |
| `stats_on` | none | Turns typing stats on. They're off until the user asks for them. |

One row under 130 dp high, themes from 130, and the week's bars from 210.
