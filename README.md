# FatsanPerms

FatsanPerms is a Folia-first permissions plugin for Paper and Folia `1.21.11`.
It provides:

- direct user permissions
- weighted groups with inheritance
- default and primary groups
- positive and negative permission nodes
- world-scoped nodes
- temporary permissions and temporary group memberships
- temporary and permanent metadata such as `prefix`, `suffix`, `role`, and custom keys
- online permission application through `PermissionAttachment`
- standard Vault permission support
- Vault Chat metadata support for prefix / suffix / custom info values
- PlaceholderAPI placeholders for TAB, scoreboards, nametags, and chat plugins

## Supported Platforms

- Paper `1.21.11`
- Folia `1.21.11`

## Java Version

- Java `21`

## Installation

1. Build the plugin with `./gradlew build`.
2. Place `build/libs/FatsanPerms-<version>.jar` in your server `plugins/` folder.
3. Optionally install `Vault` for permission/chat service integration.
4. Optionally install `PlaceholderAPI` if you want `%fatsanperms_*%` placeholders.
5. Start the server once to generate config and storage files.

## Commands

- `/fp help`
- `/fp reload`
- `/fp version`
- `/fp debug player <player>`
- `/fp user <player> info`
- `/fp user <player> permission set <node> <true|false> [world] [expiry]`
- `/fp user <player> permission unset <node> [world]`
- `/fp user <player> parent add <group> [expiry]`
- `/fp user <player> parent remove <group>`
- `/fp user <player> primarygroup set <group>`
- `/fp user <player> prefix|suffix|role set <value...> [--world <world>] [--expires <expiry>]`
- `/fp user <player> prefix|suffix|role unset [--world <world>]`
- `/fp user <player> meta set <key> <value...> [--world <world>] [--expires <expiry>]`
- `/fp user <player> meta unset <key> [--world <world>]`
- `/fp group list`
- `/fp group create <group>`
- `/fp group delete <group>`
- `/fp group <group> info`
- `/fp group <group> weight set <number>`
- `/fp group <group> permission set <node> <true|false> [world] [expiry]`
- `/fp group <group> permission unset <node> [world]`
- `/fp group <group> parent add <group>`
- `/fp group <group> parent remove <group>`
- `/fp group <group> prefix|suffix|role set <value...> [--world <world>] [--expires <expiry>]`
- `/fp group <group> prefix|suffix|role unset [--world <world>]`
- `/fp group <group> meta set <key> <value...> [--world <world>] [--expires <expiry>]`
- `/fp group <group> meta unset <key> [--world <world>]`
- `/fp apply <player>`
- `/fp export summary`

Alias: `/fatsanperms`

### Expiry Formats

The plugin accepts relative and absolute expiry values:

- `30m`
- `12h`
- `7d`
- `2026-04-11_20:00`
- `2026-04-11_20:00:00`
- `2026-04-11T17:00:00Z`

## Admin Permissions

- `fatsanperms.admin`
- `fatsanperms.reload`
- `fatsanperms.user.modify`
- `fatsanperms.group.modify`
- `fatsanperms.debug`

## Storage Layout

- `plugins/FatsanPerms/config.yml`
- `plugins/FatsanPerms/messages_en.yml`
- `plugins/FatsanPerms/messages_tr.yml`
- `plugins/FatsanPerms/data/groups/<group>.yml`
- `plugins/FatsanPerms/data/users/<uuid>.yml`
- `plugins/FatsanPerms/exports/summary-<timestamp>.txt`

Group and user YAML files store:

- permissions
- temporary expirations
- group memberships
- metadata entries such as `prefix`, `suffix`, `role`, or custom keys

## PlaceholderAPI

When PlaceholderAPI is installed, FatsanPerms registers an internal expansion with these placeholders:

- `%fatsanperms_prefix%`
- `%fatsanperms_suffix%`
- `%fatsanperms_role%`
- `%fatsanperms_primary_group%`
- `%fatsanperms_weight%`
- `%fatsanperms_meta_<key>%`

Example TAB / scoreboard usage:

- display the resolved rank: `%fatsanperms_role%`
- display the resolved prefix: `%fatsanperms_prefix%`
- sort by primary group weight with a placeholder-based sorting rule using `%fatsanperms_weight%`

## Folia / Paper Notes

- FatsanPerms uses Paper/Folia scheduler APIs for async work, global tasks, and player-safe refreshes.
- Player permission refreshes are scheduled through the player's scheduler so attachment updates stay safe on Folia.
- Disk I/O is kept off gameplay threads after startup.
- Metadata resolution is cached with the same invalidation rules as permissions.

## Vault Support

- Standard Vault permission service registration is implemented when Vault is present.
- Vault Chat registration is also implemented for prefix, suffix, and generic metadata access.
- The plugin still starts cleanly when Vault is not installed.

## Current Limitations

- Wildcard permissions are expanded against the server's known registered permission nodes when building live attachments. Direct Vault checks still use the full internal resolver.
- FatsanPerms exposes metadata to TAB cleanly through PlaceholderAPI and Vault Chat, but TAB-side sorting / formatting still depends on your TAB configuration using those placeholders or the detected primary group.
