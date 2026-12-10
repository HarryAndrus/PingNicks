# Team Nicknames

A client-side Fabric mod that shows your own nicknames in place of player names, on your screen only.
If `dr4nkalt1` pings, you see **girlscout pinged**.

It works with CosmicPings without touching it. Instead of editing that mod, it swaps names at the moment
CosmicPings draws its ping labels. Nametags, the tab list, the scoreboard and chat keep showing real names.

Nothing is sent to the server, and other mods still see the real names, so CosmicPings' own logic keeps working.
Enemies never see your nicknames. They only see `dr4nkalt1`, `dr4nkalt2`, and so on.

## Nicknames

Nicknames are built into the mod. The `nicknames` section of `teamnicknames.json` is ignored, so an old
or shared config can't add, change or bring back a name. Nicknames cannot be changed in game:

| Player | Shows as |
|---|---|
| `girlscoutalt` | `Virm` |
| `girlscoutalt0` | `DamageDoer` |
| `girlscoutalt1` | `SofusJørgensen` |
| `girlscoutalt2` | `PayPalDeals` |
| `girlscoutalt3` | `Destined2Win` |
| `girlscoutalt4` | `4ktGabe` |
| `girlscoutalt6` | `VerifiedUsr` |
| `girlscoutalt7` | `LightGreyPanda` |
| `girlscoutalt8` | `G0Getter` |
| `girlscoutalt9` | `Dr4nk` |
| `girlscoutalt10` | `PottingUp` |
| `girlscoutalt12` | `VoidMaster4051` |
| `chokeslammer` | `Malen` |
| `IRageCheat4FunXd` | `xPipy` |

These players' names and ping beams are recoloured in CosmicPings (also locked):

| Player | Name colour |
|---|---|
| `girlscoutalt4` | bright blue (`#1E90FF`) |
| `girlscoutalt3` | yellow (`#FFFF00`) |

`/nicks` (or `/nicks list`) shows the nicknames. To change them, edit `lockedNicknames()` in `NickConfig.java` and rebuild.
Other settings still live in `.minecraft/config/teamnicknames.json` (on Lunar, the Lunar profile's `config` folder).

`format` sets how a swapped name is shown. `{nick}` is the nickname and `{name}` is the real name.
For example, `"{nick} ({name})"` shows `girlscout (dr4nkalt1)`, which is handy while you're setting things up.

### Where names are swapped

| Setting | Default | What it does |
|---|---|---|
| `pingsOnly` | `true` | Only swap names in text drawn by the ping mod. Set it to `false` to swap names everywhere. |
| `alsoInChat` | `false` | Also swap names in chat, which includes ping messages and every other chat line. |
| `pingMods` | `["cosmicpings","cosmic","minecoin"]` | Text used to recognise the ping mod by its class names or jar file name. |
| `debug` | `false` | Writes to the game log which mod drew a nicknamed name. Use it if the pings stop being swapped. |

### Instant pings (Cosmic Official Modpack)

| Setting | Default | What it does |
|---|---|---|
| `instantPings` | `true` | Removes the wait between Team Pings. |

Normally every ping press sends `/chat a` and waits for the server to answer
`New Active Chat Channel: Alliance` before the ping goes out, so pressing fast drops pings.
With `instantPings` on, the first ping works as usual. After that, every press sends its ping
straight away, because alliance chat is already active. If the server reports any other chat channel,
or you change world or disconnect, the next ping switches back to alliance chat first, so pings never
go to public chat. The server's own chat cooldown still applies.

Pings also last **20 seconds** by default (the modpack's own limit is 2 minutes). Change it in game with
`/nicks pingtime <seconds>` (`/nicks pingtime` alone shows the current value), or set `pingSeconds` in the config file, and spamming pings no longer
deletes your previous ones: every ping stays on screen until its time is up.

Matching ignores capital letters and only matches whole names: `alt1` will not match inside `dr4nkalt1` or `alt12`.

## Building the jar (no setup needed)

1. Create a new GitHub repository and upload this whole folder, including the `.github` folder.
2. Open the **Actions** tab and wait for the **Build** run to finish (a few minutes).
3. Open the run and download the artifact for your version:
   `team-nicknames-mc1.21.11`, `team-nicknames-mc1.21.8`, or `team-nicknames-mc1.20.4`.
4. Unzip it and put the `.jar` in your mods folder. On Lunar Client, drag it into the Mods tab of
   that version's settings, the same way you installed CosmicPings.

To build locally instead, install JDK 21 and Gradle 9.2+, then run:

```
gradle build -Pminecraft_version=1.21.8 -Pfabric_api_version=0.136.0+1.21.8 -Pjava_version=21
```

The jar ends up in `build/libs/`.

## Known limits

- If a server colours each letter of a name separately, the name is split into pieces and won't match.
  Normal rank-coloured names work fine.
- On 1.20.4, text that a mod draws as a plain string, rather than as a chat component, is not swapped.
  On 1.21.6 and newer, all of it is swapped.
- Wrapped chat lines are measured with the real name. A very long nickname can make a line run a few pixels wider.
