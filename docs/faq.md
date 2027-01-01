# FAQ and troubleshooting

## The plugin doesn't load (UnsupportedClassVersionError)

The server needs **Java 25** and **Paper 26.3**. Check the Java runtime used to start the server with `java -version`.

## The game can't start

The message tells why:

- **only X of Y players are there**: wait for more players, or test with `/sg game <arena> start --force`.
- **the map or spawn points are missing**: check `/sg arena <arena> info` and finish the arena setup.
- **the game has already started**: players can watch with `/sg spectate <arena>`; wait for the round to end or stop it as an admin.

## The game of an arena can't be created

`/sg arena <arena> creategame` tells why: the map is missing in `maps/`, the arena is being edited (`/sg arena save` first), it already has a game or the server is the lobby server of a network (no games there).

## A player can't join

The game may be full or already running. They can watch with `/sg spectate <arena>` if spectators are enabled. On a game server of a network, the same checks happen before they connect; see [Network](network.md).

## Does the plugin change my normal world?

No. Every round plays in a copy of its map. A player's inventory, location, health and other state are saved when they join a game and restored when they leave, including after a server crash.

## A player died by mistake (lag, bug, ...)

An admin can use `/sg game <arena> revive <player>` to bring them back into the round. Their items may need to be restored separately.

## Can I change the settings during the game?

Yes: change `config.yml` and run `/sg reload`. An arena cannot be edited while it has a game; use `/sg arena <arena> removegame` first.

## Bounties and sponsors say they need an economy plugin

Install [Vault](integrations.md#economy) (or VaultUnlocked) **and** an economy plugin such as EssentialsX. Free sponsor items (`price: 0`) and reward commands work without an economy plugin.

## An item, potion or enchantment is too strong

Use the `modules.restrictions` settings in `config.yml` to restrict items and effects. See [Configuration](configuration.md).

## The leaderboard hologram or sign is empty

Top lists are updated periodically and require `stats.enabled: true`. Check that the relevant statistics are enabled and that the leaderboard refers to the `survival-games` game type.

## Does it run on Folia?

No. LayHG manages separate game worlds and uses server scheduling and scoreboard features that require Paper-compatible scheduling. Use Paper 26.3.
