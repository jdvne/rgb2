# cmd-and-ctrl

Command and control: small tweaks to controls and settings (issue #101). The mod id is `cmd_and_ctrl`. Everything happens on the client; a server only loads the self-test.

## Devine preferences

The pause menu has a button, **Switch to Devine Preferences**. It saves the settings below as they are and sets them:

| Setting | To |
|---|---|
| Attack/Destroy | right mouse button |
| Use Item/Place Block | left mouse button |
| Gunner's fire and scope keys | along with attack and use, if they were on the same button as those; else left alone |
| FOV | Quake Pro (110) |
| View Bobbing | off |
| GUI Scale | 3 (a window too small for it shows the largest that fits) |
| Single Fog (Sodium Extra) | Off, and Multi Dimension Fog off, without which Single Fog doesn't count |
| Master volume | 50% |
| Weather volume | 10% |
| Music volume | 0% |

The button then says **Revert Devine Preferences** and puts exactly these settings back to the saved values, including any that were changed by hand in between.
The next switch saves anew.

The saved values are in `config/cmd_and_ctrl.json`, written before anything is changed, with a copy in `cmd_and_ctrl.json.bak` that stands in if the file can't be
read. If they can't be written, nothing is switched. `/cmdandctrl` (any player, client only) lists the settings as they are, and the saved values.

## Code

- `client/DevineSettings` is the list: a new setting is one line there. A `Setting` is an id (its name in the file, so don't change it later), a getter, a setter and the preferred value, all as text.
- `Preferences` (saving, switching, reverting) and `Spot` (a free place for the button: under the menu, else a corner) know nothing of the client; `/cmd_and_ctrl selftest` (`CMDCTRL_SELFTEST`) checks them in `./dev smoke`.
- `client/SodiumExtra` reaches Sodium Extra's options by reflection (fog distance 33 is its "Off"), since the pack runs without it too.
- The GUI scale is set past the option's own check (`SimpleOptionAccessor`), which would cut it, and the saved one, down to what fits the window at that moment.
- Buttons that don't belong to Minecraft's own list of a screen's (Essential draws its own) aren't seen by `Spot`.
