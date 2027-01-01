# Privacy

## Telemetry

LayHG does not send bStats usage statistics or Sentry error reports in this build. The bStats project ID is disabled and the Sentry DSN is empty; error reporting is disabled in the default configuration.

## Update checker

When `update-checker.enabled` is true, LayHG checks the public GitHub releases for a newer version when the server starts and periodically while it is running. This request is made to GitHub; it does not include player names, UUIDs or server configuration.

Set `update-checker.enabled: false` to disable these requests.

## Server data

LayHG stores game data required to operate the server, including arena configuration, player statistics, inventories temporarily saved while players are in games, replay recordings and optional leaderboard data. Storage locations and optional database integrations are documented in [Configuration](configuration.md).

The server owner controls access to these files and any external services configured through optional integrations such as Vault, Discord webhooks, MySQL or a proxy network.
