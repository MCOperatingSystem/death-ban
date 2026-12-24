# Death Ban

Hardcore for servers: die and you're banned.

Server-side Fabric mod: it goes on the server only, players join with a normal game.

Minecraft 1.21.11, 26.1, 26.1.1, 26.1.2, 26.2, 26.3 and 26.4. Requires Fabric API.

- Any death bans the player and disconnects them. Their items drop as usual.
- The ban reason is the death message, e.g. "Steve was slain by Zombie".
- It's a normal ban: `/pardon Steve` lets them back in, and they respawn when they join.
  (With `hardcore=true` in `server.properties`, Minecraft itself makes them a spectator instead.)
- Operators aren't exempt. If you ban yourself, use `pardon` in the server console.
- A simulated player (Carpet) that dies bans the player whose name it has.
- With [Invisible Killer](https://github.com/MCOperatingSystem/invisible-killer), a player killed by someone
  invisible only gets "Steve died" as the reason.

## Building

`./gradlew build` builds a jar for every Minecraft version into `versions/<mc>/build/libs` (JDK 25).
`./smoketest.sh 26.3 1.21.11` starts a real server for each version and checks the mod in it.
Every merge to `main` publishes a release with all jars and `builds.json`.

## License

GPL-3.0-or-later
