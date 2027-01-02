# AsyncProfileLookups

AsyncProfileLookups is a server-side Fabric and NeoForge mod for Minecraft 26.4.1 that keeps the server running while `/op`, `/deop`, `/ban`, `/pardon` and `/whitelist` look up a player it doesn't know yet.

## Features

- **No freeze**: Minecraft stops the whole server until Mojang answers, this mod says `Looking up <name>...` and finishes the command when the answer arrives
- **Same result**: the messages, permissions, suggestions and lists are Minecraft's own, and a known name is handled at once
- **Offline mode**: a name Mojang doesn't know or can't be asked about gets the offline ID, as in Minecraft
- **Lookup limit**: one new name a second per player, 20 a minute and 400 an hour, with the console, RCON and command blocks counting as one player, and about 33 new names in two minutes for the whole server
- **Late answers**: a player found after more than 30 seconds is remembered but not acted on, and you are asked to run the command again

## Requirements

- Minecraft 26.4.1
- Java 25+
- Fabric Loader 0.20.0+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.4.0.0-beta+
- [BrainageLib](https://github.com/brainage04/BrainageLib) 1.0.0+ and below 2.0.0 ([download the latest release](https://github.com/brainage04/BrainageLib/releases/latest))

## Commands

- `/asyncprofilelookups help` - explains how the server handles unknown names and lists the lookup commands you can use

- `/op <player>`, `/deop <player>`
- `/ban <player> [reason]`, `/pardon <player>`
- `/whitelist <add|remove> <player>`

## Compatibility

Another mod that replaces one of these commands after this one wins, and that command then waits for Mojang again. If another mod replaces the server's list of known names, every name is looked up. In a command block or function, a command that starts a lookup counts as successful before the answer arrives.

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - BrainageLib setup for local builds and GameTests
